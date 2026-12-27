package vn.graphplatform.operations.backup.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.missing;

import jakarta.annotation.PostConstruct;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.operations.backup.domain.Backup;

/**
 * Các file sao lưu trên đĩa. Mỗi bản là một file zip: {@code manifest.json} nói đây là đồ thị nào, {@code schema.json}
 * là schema, còn {@code data/} là các file của kho RocksDB.
 */
@Component
class BackupFiles {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    /** Cách xếp file hiện nay. Sau này đổi thì tăng lên, để máy chủ cũ biết mình không đọc được. */
    private static final int FORMAT = 1;

    private static final String MANIFEST = "manifest.json";
    private static final String SCHEMA = "schema.json";
    private static final String DATA = "data/";
    /** File đang viết dở. */
    static final String PARTIAL = ".part";

    record Manifest(
            int format,
            String space,
            String graph,
            String nickname,
            LocalDateTime createdAt,
            Map<String, Object> variables) {
        Manifest(String space, String graph, String nickname, LocalDateTime createdAt, Map<String, Object> variables) {
            this(FORMAT, space, graph, nickname, createdAt, variables);
        }
    }

    /** Một file đã viết xong nhưng chưa mang tên thật, để file hỏng không bao giờ bị nhầm là bản sao lưu. */
    record Partial(Path path, String name) {}

    private final Path directory;

    BackupFiles(@Value("${graph.backup.directory:./data/backups}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    @PostConstruct
    void createDirectory() throws IOException {
        Files.createDirectories(directory);
    }

    /**
     * Máy chủ dừng đột ngột thì file viết dở còn lại, không dùng được nữa. Chỉ dọn khi đã là máy chính: trong cụm, các
     * máy dùng chung thư mục này, nên một máy vừa khởi động mà dọn là xóa mất file máy chính đang viết.
     */
    @EventListener(LeadershipTaken.class)
    void onLeadershipTaken() throws IOException {
        deletePartial();
    }

    void deletePartial() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(PARTIAL)).toList()) {
                Files.delete(file);
            }
        }
    }

    /** @param progress nhận số phần trăm đã xong, báo lỗi ở đó thì dừng viết */
    Partial write(Manifest manifest, String schema, Path data, IntConsumer progress) throws IOException {
        Partial partial = partial(manifest);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(partial.path));
                Stream<Path> list = Files.list(data)) {
            // Dữ liệu trong kho đã nén sẵn, nén thêm chỉ tốn thời gian.
            zip.setLevel(Deflater.BEST_SPEED);
            add(zip, MANIFEST, JSON.writeValueAsBytes(manifest));
            add(zip, SCHEMA, schema.getBytes(StandardCharsets.UTF_8));
            List<Path> files = list.sorted().toList();
            long total = 0;
            for (Path file : files) {
                total += Files.size(file);
            }
            Copier copier = new Copier(total, progress);
            for (Path file : files) {
                zip.putNextEntry(new ZipEntry(DATA + file.getFileName()));
                try (InputStream in = Files.newInputStream(file)) {
                    copier.copy(in, zip);
                }
                zip.closeEntry();
            }
        } catch (IOException | RuntimeException | Error e) {
            Files.deleteIfExists(partial.path);
            throw e;
        }
        return partial;
    }

    /** Nhận một file từ ngoài vào, báo lỗi nếu không phải bản sao lưu đọc được. */
    Partial receive(InputStream in) throws IOException {
        Path path = directory.resolve(UUID.randomUUID() + PARTIAL);
        try {
            Files.copy(in, path);
            return new Partial(path, name(manifest(path)));
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(path);
            throw e;
        }
    }

    Manifest manifest(Path file) {
        return read(file, zip -> {
            Manifest manifest = JSON.readValue(text(zip, MANIFEST), Manifest.class);
            if (manifest.format() > FORMAT) {
                throw bad("Bản sao lưu này do một phiên bản mới hơn tạo ra, máy chủ này không đọc được");
            }
            return manifest;
        });
    }

    String schema(Path file) {
        return read(file, zip -> text(zip, SCHEMA));
    }

    /** Bung phần dữ liệu ra một thư mục chưa có. */
    void extract(Path file, Path folder, IntConsumer progress) {
        read(file, zip -> {
            Files.createDirectory(folder);
            List<? extends ZipEntry> entries = zip.stream()
                    .filter(entry -> entry.getName().startsWith(DATA))
                    .toList();
            Copier copier =
                    new Copier(entries.stream().mapToLong(ZipEntry::getSize).sum(), progress);
            for (ZipEntry entry : entries) {
                String name = entry.getName().substring(DATA.length());
                // File từ ngoài vào có thể chứa tên như ../../x để ghi đè chỗ khác.
                if (!name.matches("[A-Za-z0-9_-]+(\\.[a-z]+)?")) {
                    throw bad("File sao lưu có phần lạ: %s", entry.getName());
                }
                try (OutputStream out = Files.newOutputStream(folder.resolve(name))) {
                    unpack(zip, entry, in -> copier.copy(in, out));
                }
            }
            return null;
        });
    }

    /** Cho file mang tên thật, từ đây nó mới là một bản sao lưu. */
    void keep(Partial partial) throws IOException {
        Files.move(partial.path, directory.resolve(partial.name), StandardCopyOption.ATOMIC_MOVE);
    }

    void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Path file(Backup backup) {
        return directory.resolve(backup.file());
    }

    /** Tên file có cả giờ và một đoạn ngẫu nhiên, nên hai bản không bao giờ trùng tên. */
    private Partial partial(Manifest manifest) throws IOException {
        Files.createDirectories(directory);
        String name = name(manifest);
        return new Partial(directory.resolve(name + PARTIAL), name);
    }

    private static String name(Manifest manifest) {
        for (String part : new String[] {manifest.space(), manifest.graph()}) {
            if (part == null || !part.matches("[A-Za-z][A-Za-z0-9_]{0,47}")) {
                throw bad("File sao lưu ghi tên đồ thị không hợp lệ");
            }
        }
        return manifest.space() + "-" + manifest.graph() + "-" + TIME.format(manifest.createdAt()) + "-"
                + UUID.randomUUID().toString().substring(0, 8) + ".zip";
    }

    private interface ZipWork<T> {
        T run(ZipFile zip) throws IOException;
    }

    private static <T> T read(Path file, ZipWork<T> work) {
        if (!Files.isRegularFile(file)) {
            throw missing("File sao lưu %s không còn trên máy chủ", file.getFileName());
        }
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return work.run(zip);
        } catch (ZipException | EOFException | JacksonException e) {
            throw bad("File sao lưu bị hỏng hoặc không phải do hệ thống này tạo ra");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private static String text(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) {
            throw new ZipException("thiếu " + name);
        }
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        unpack(zip, entry, in -> in.transferTo(content));
        return content.toString(StandardCharsets.UTF_8);
    }

    private interface Reading {
        void read(InputStream in) throws IOException;
    }

    /** Java không tự so mã kiểm khi đọc file zip, nên phải so ở đây: sai một bit là báo lỗi. */
    private static void unpack(ZipFile zip, ZipEntry entry, Reading reading) throws IOException {
        try (CheckedInputStream in = new CheckedInputStream(zip.getInputStream(entry), new CRC32())) {
            reading.read(in);
            if (in.getChecksum().getValue() != entry.getCrc()) {
                throw new ZipException("sai mã kiểm của " + entry.getName());
            }
        }
    }

    /** Chép nhiều file và báo đã được bao nhiêu phần trăm của tất cả. */
    private static final class Copier {
        private final byte[] buffer = new byte[1 << 16];
        private final long total;
        private final IntConsumer progress;
        private long done;

        Copier(long total, IntConsumer progress) {
            this.total = Math.max(total, 1);
            this.progress = progress;
        }

        void copy(InputStream in, OutputStream out) throws IOException {
            for (int size; (size = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, size);
                done += size;
                progress.accept((int) Math.min(99, done * 100 / total));
            }
        }
    }
}
