package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/** Các file người dùng tải lên. Tên file trên đĩa do máy chủ đặt. */
@Component
public class UploadStorage {
    private static final Duration UNUSED_KEPT = Duration.ofDays(1);
    private static final String ID = "[0-9a-f-]{36}";

    private final Path directory;
    private final DataSize limit;

    UploadStorage(
            @Value("${graph.ingest.directory:./data/ingest}") Path root,
            @Value("${graph.ingest.upload-limit:2GB}") DataSize limit)
            throws IOException {
        this.directory =
                Files.createDirectories(root.toAbsolutePath().normalize().resolve("uploads"));
        this.limit = limit;
    }

    /** Cất một file tải lên, trả về mã của nó. */
    public String receive(InputStream in) throws IOException {
        String id = UUID.randomUUID().toString();
        Path file = directory.resolve(id);
        try (OutputStream out = Files.newOutputStream(file)) {
            byte[] buffer = new byte[1 << 16];
            long total = 0;
            for (int size; (size = in.read(buffer)) > 0; ) {
                total += size;
                if (total > limit.toBytes()) {
                    throw bad("File lớn quá %d MB", limit.toMegabytes());
                }
                out.write(buffer, 0, size);
            }
            if (total == 0) {
                throw bad("File trống");
            }
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(file);
            throw e;
        }
        return id;
    }

    public Path file(String id) {
        if (id == null || !id.matches(ID)) {
            throw bad("Chưa tải file lên");
        }
        Path file = directory.resolve(id);
        if (!Files.isRegularFile(file)) {
            throw missing("File đã tải lên không còn trên máy chủ, hãy tải lại");
        }
        return file;
    }

    public void delete(String id) {
        if (id != null && id.matches(ID)) {
            delete(directory.resolve(id));
        }
    }

    /** Xóa những file tải lên rồi mà không tạo nguồn. */
    public void deleteUnused(Set<String> used) throws IOException {
        Instant oldest = Instant.now().minus(UNUSED_KEPT);
        List<Path> files;
        try (Stream<Path> list = Files.list(directory)) {
            files = list.filter(file -> !used.contains(file.getFileName().toString()))
                    .toList();
        }
        for (Path file : files) {
            if (Files.getLastModifiedTime(file).toInstant().isBefore(oldest)) {
                delete(file);
            }
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
