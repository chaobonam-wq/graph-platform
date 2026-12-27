package vn.graphplatform.store.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.util.FileSystemUtils;
import vn.graphplatform.store.error.MissingStoreException;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.log.Change;

/**
 * Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung. Làm lại một thay đổi đã làm rồi thì không
 * sao: mỗi kho nhớ mình đã theo tới đâu. Nhờ vậy máy tắt đột ngột chỉ cần đọc lại nhật ký từ một chỗ chắc chắn đã xuống
 * ổ đĩa.
 *
 * <p>Người gọi phải tự lo để mỗi lúc chỉ có một luồng ở trong lớp này, trừ {@link #flush}.
 */
public final class Replica {
    /** Kho bị bỏ thì có thêm một file mang tên này, trong đó là số thứ tự của lần xóa. */
    private static final String DELETED = ".deleted";

    private final GraphStores stores;
    private final Map<String, CompletableFuture<Void>> closing = new ConcurrentHashMap<>();

    Replica(GraphStores stores) {
        this.stores = stores;
    }

    /** @param shortcut xem {@link vn.graphplatform.store.log.ChangeLog#append} */
    public void apply(Change change, long index, LongPredicate shortcut) {
        switch (change) {
            case Change.Create(String store) -> create(store);
            case Change.Copy(String from, String to) -> copy(from, to);
            case Change.Delete(String store) -> delete(store, index);
            case Change.Write(String store, List<byte[]> batches) -> {
                if (!dropped(store) && (shortcut == null || !shortcut.test(index))) {
                    existing(store).follow(batches, index);
                }
            }
            case Change.Check(List<String> names) ->
                names.stream().filter(name -> !dropped(name)).forEach(this::existing);
        }
    }

    private void create(String store) {
        // Có CURRENT là lần tạo trước đã xong. Chưa có thì phần dở dang bỏ đi được, vì chưa ai ghi gì vào đó.
        if (dropped(store) || Files.exists(stores.folder(store).resolve("CURRENT"))) {
            return;
        }
        deleteFolder(stores.folder(store));
        stores.createHere(store);
    }

    private void copy(String from, String to) {
        // Kho chỉ hiện ra dưới tên này khi đã chép xong, nên có là đủ.
        if (dropped(to) || Files.exists(stores.folder(to))) {
            return;
        }
        // Kho gốc bị bỏ rồi mà bản chép chưa có thì chính bản chép cũng bị bỏ ở phía sau: chép xong mới tới lượt xóa.
        existing(from).copyTo(stores.folder(to));
    }

    private void delete(String store, long index) {
        if (!Files.exists(stores.folder(store))) {
            return;
        }
        try {
            Files.writeString(marker(store), Long.toString(index));
        } catch (IOException e) {
            throw new StoreException("Không đánh dấu được kho đã bỏ " + store, e);
        }
        // Có người đang đọc thì cứ để họ đọc nốt, nhật ký không chờ.
        GraphStore open = stores.forget(store);
        if (open != null) {
            closing.put(
                    store,
                    CompletableFuture.runAsync(
                            open::close, work -> Thread.ofVirtual().start(work)));
        }
    }

    private GraphStore existing(String store) {
        if (!Files.exists(stores.folder(store))) {
            throw new MissingStoreException(store);
        }
        return stores.open(store);
    }

    /** Đưa mọi thứ đã làm theo xuống ổ đĩa, để không cần giữ phần nhật ký đó nữa. */
    public void sync() {
        stores.opened().forEach(GraphStore::sync);
    }

    /**
     * Dọn những kho đã bỏ.
     *
     * @param synced mọi thay đổi tới số này đã chắc chắn nằm trên ổ đĩa
     * @param from nhật ký sẽ không bao giờ được đọc lại từ trước số này
     */
    public void clean(long synced, long from) {
        for (Path marker : list(path -> name(path).endsWith(DELETED))) {
            long index = indexIn(marker);
            String store = name(marker).substring(0, name(marker).length() - DELETED.length());
            if (index > synced
                    || !closing.getOrDefault(store, CompletableFuture.completedFuture(null))
                            .isDone()) {
                continue;
            }
            closing.remove(store);
            deleteFolder(stores.folder(store));
            // Cái dấu ở lại lâu hơn: đọc lại nhật ký mà gặp kho này thì phải biết là nó đã bị bỏ, chứ không phải bị
            // thiếu.
            if (index <= from) {
                deleteFile(marker);
            }
        }
    }

    /** Nhật ký mới tinh thì đánh số lại từ đầu, nên phải quên những số cũ. */
    public void restart() {
        names().forEach(name -> stores.open(name).forgetFollowed());
        list(path -> name(path).endsWith(DELETED)).forEach(marker -> {
            deleteFolder(stores.folder(name(marker).substring(0, name(marker).length() - DELETED.length())));
            deleteFile(marker);
        });
    }

    /** Tên mọi kho đang có. */
    public List<String> names() {
        return list(path -> Files.isDirectory(path)
                        && !name(path).startsWith(".")
                        && !name(path).startsWith(GraphStores.TEMPORARY))
                .stream()
                .map(Replica::name)
                .filter(name -> !dropped(name))
                .sorted()
                .toList();
    }

    /** Đẩy phần lớn dữ liệu xuống file trước khi {@link #copyTo}, để lúc phải dừng lại thì còn rất ít việc. */
    public void flush() {
        stores.opened().forEach(GraphStore::flush);
    }

    /**
     * Chép mọi kho sang thư mục khác. Trong lúc đó không thay đổi nào được làm theo thì mọi bản chép là của cùng một
     * thời điểm.
     */
    public void copyTo(Path folder) {
        names().forEach(name -> stores.open(name).copyTo(folder.resolve(name)));
    }

    /**
     * Bỏ hết các kho ở đây, thay bằng bộ kho chép từ máy khác. Đứt giữa chừng thì gọi lại với cùng danh sách là làm
     * nốt.
     *
     * @param ready thư mục chứa các kho vừa chép về, cùng ổ đĩa với các kho ở đây
     * @param names tên mọi kho phải có sau khi xong
     */
    public void replaceAll(Path ready, List<String> names) {
        stores.closeAll();
        closing.values().forEach(CompletableFuture::join);
        closing.clear();
        for (String name : names) {
            if (!Files.exists(ready.resolve(name))) {
                continue;
            }
            deleteFolder(stores.folder(name));
            try {
                Files.move(ready.resolve(name), stores.folder(name));
            } catch (IOException e) {
                throw new StoreException("Không đưa được kho " + name + " vào chỗ", e);
            }
        }
        list(path -> name(path).endsWith(DELETED)).forEach(Replica::deleteFile);
        names().stream().filter(name -> !names.contains(name)).forEach(name -> deleteFolder(stores.folder(name)));
    }

    private boolean dropped(String store) {
        return Files.exists(marker(store));
    }

    private Path marker(String store) {
        return stores.folder(store + DELETED);
    }

    private List<Path> list(Predicate<Path> kind) {
        Path directory = stores.folder("");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> all = Files.list(directory)) {
            return all.filter(kind).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String name(Path path) {
        return path.getFileName().toString();
    }

    private static long indexIn(Path marker) {
        try {
            String text = Files.readString(marker);
            // Trống là máy tắt đúng lúc đang đánh dấu; lần xóa đó sẽ được làm lại.
            return text.isBlank() ? Long.MAX_VALUE : Long.parseLong(text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteFolder(Path folder) {
        try {
            FileSystemUtils.deleteRecursively(folder);
        } catch (IOException e) {
            throw new StoreException("Không xóa được thư mục " + folder, e);
        }
    }
}
