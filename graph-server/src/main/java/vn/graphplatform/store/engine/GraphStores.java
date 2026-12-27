package vn.graphplatform.store.engine;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import vn.graphplatform.store.config.StoreProperties;
import vn.graphplatform.store.error.StoreClosedException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.Change;
import vn.graphplatform.store.log.ChangeLog;

/** Mở, tạo và xóa kho dữ liệu. Mỗi kho mang một tên ngẫu nhiên; đồ thị nào dùng kho nào thì ghi ở bảng graph. */
@Component
@EnableConfigurationProperties(StoreProperties.class)
public class GraphStores implements AutoCloseable {
    /** Đầu tên của những thư mục chỉ dùng tạm, còn sót lại sau khi máy chủ dừng đột ngột thì xóa được ngay. */
    static final String TEMPORARY = "tmp-";

    private final Path directory;
    private final StoreEngine engine;
    private final Map<String, GraphStore> stores = new ConcurrentHashMap<>();
    /**
     * Mở kho thì giữ khóa đọc, báo tắt thì giữ khóa ghi. RocksDB không tự kiểm tra: mở một kho sau khi {@link #engine}
     * đã đóng là đụng vào bộ nhớ đã trả lại, và cả tiến trình Java sập theo chứ không chỉ báo lỗi.
     */
    private final ReadWriteLock opening = new ReentrantReadWriteLock();

    private boolean stopping;
    /** Nhật ký chung của các máy chủ; null là chỉ có một máy, ghi thẳng xuống đây. */
    private ChangeLog log;

    public GraphStores(StoreProperties settings) {
        this.directory = settings.directory().toAbsolutePath().normalize();
        this.engine = new StoreEngine(settings);
        deleteTemporary();
    }

    /** Từ giờ mọi thay đổi đi qua nhật ký chung. Phải gọi trước khi có ai mở kho. */
    public Replica join(ChangeLog log) {
        if (!stores.isEmpty()) {
            throw new IllegalStateException("Đã có kho được mở trước khi vào cụm");
        }
        this.log = log;
        return new Replica(this);
    }

    private void deleteTemporary() {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> folders = Files.list(directory)) {
            for (Path folder : folders.filter(
                            path -> path.getFileName().toString().startsWith(TEMPORARY))
                    .toList()) {
                FileSystemUtils.deleteRecursively(folder);
            }
        } catch (IOException e) {
            throw new StoreException("Không dọn được thư mục " + directory, e);
        }
    }

    /** Tên một thư mục tạm chưa có, cùng ổ đĩa với các kho nên chép và đổi chỗ gần như tức thì. */
    public Path temporary() {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new StoreException("Không tạo được thư mục " + directory, e);
        }
        return folder(TEMPORARY + newName());
    }

    /** Lấy dữ liệu đã chuẩn bị sẵn trong một thư mục tạm làm kho mới. */
    public GraphStore adopt(Path prepared, String name) {
        if (log != null) {
            return send(prepared, name);
        }
        try {
            Files.move(prepared, folder(name));
        } catch (IOException e) {
            throw new StoreException("Không chuyển được " + prepared + " thành kho mới", e);
        }
        return open(name);
    }

    /**
     * Các máy khác không có thư mục này, nên phải gửi từng phần qua nhật ký. Kho chưa thuộc đồ thị nào nên chưa ai thấy
     * nó dở dang.
     */
    private GraphStore send(Path prepared, String name) {
        GraphStore store = create(name);
        GraphStore source = opening(() -> engine.open(prepared, name, null));
        try {
            store.fillFrom(source, batch -> log.append(new Change.Write(name, List.of(batch)), null));
        } finally {
            source.close();
        }
        try {
            FileSystemUtils.deleteRecursively(prepared);
        } catch (IOException e) {
            throw new StoreException("Không xóa được thư mục " + prepared, e);
        }
        return store;
    }

    public static String newName() {
        return UUID.randomUUID().toString();
    }

    public GraphStore open(String name) {
        GraphStore opened = stores.get(name);
        return opened != null
                ? opened
                : opening(() -> stores.computeIfAbsent(name, n -> engine.open(folder(n), n, log)));
    }

    public GraphStore create(String name) {
        if (log == null) {
            return createHere(name);
        }
        log.append(new Change.Create(name), null);
        return open(name);
    }

    GraphStore createHere(String name) {
        return opening(() -> stores.computeIfAbsent(name, n -> engine.create(folder(n), n, log)));
    }

    private GraphStore opening(Supplier<GraphStore> work) {
        opening.readLock().lock();
        try {
            if (stopping) {
                throw StoreClosedException.stopping();
            }
            return work.get();
        } finally {
            opening.readLock().unlock();
        }
    }

    public void copy(String from, String to) {
        if (log != null) {
            log.append(new Change.Copy(from, to), null);
            return;
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new StoreException("Không tạo được thư mục " + directory, e);
        }
        open(from).copyTo(folder(to));
    }

    /** Chờ những ai đang dùng kho xong việc, rồi đóng và xóa hẳn. Trong cụm thì không chờ, thư mục được dọn sau. */
    public void delete(String name) {
        if (log != null) {
            log.append(new Change.Delete(name), null);
            return;
        }
        GraphStore store = stores.remove(name);
        if (store != null) {
            store.close();
        }
        try {
            FileSystemUtils.deleteRecursively(folder(name));
        } catch (IOException e) {
            throw new StoreException("Không xóa được thư mục " + folder(name), e);
        }
    }

    /** Ổ đĩa chứa các kho còn trống bao nhiêu, và tất cả là bao nhiêu. */
    public record Disk(long free, long total) {}

    public Disk disk() {
        try {
            Files.createDirectories(directory);
            FileStore drive = Files.getFileStore(directory);
            return new Disk(drive.getUsableSpace(), drive.getTotalSpace());
        } catch (IOException e) {
            throw new StoreException("Không đọc được số liệu của ổ đĩa chứa " + directory, e);
        }
    }

    public Path folder(String name) {
        return directory.resolve(name);
    }

    GraphStore forget(String name) {
        return stores.remove(name);
    }

    Collection<GraphStore> opened() {
        return List.copyOf(stores.values());
    }

    void closeAll() {
        stores.values().forEach(GraphStore::close);
        stores.clear();
    }

    @Override
    public void close() {
        // Chờ những kho đang mở dở mở xong, để không sót kho nào chưa đóng.
        opening.writeLock().lock();
        stopping = true;
        opening.writeLock().unlock();
        closeAll();
        engine.close();
    }
}
