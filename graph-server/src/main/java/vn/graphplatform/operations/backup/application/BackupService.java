package vn.graphplatform.operations.backup.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.IntConsumer;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.FileSystemUtils;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.event.SpaceDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.operations.backup.application.BackupFiles.Manifest;
import vn.graphplatform.operations.backup.application.BackupFiles.Partial;
import vn.graphplatform.operations.backup.application.GraphSnapshots.Snapshot;
import vn.graphplatform.operations.backup.domain.Backup;
import vn.graphplatform.operations.backup.persistence.BackupRepository;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

/**
 * Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại. Việc nặng chạy ở nền, xem {@link BackupTasks}.
 */
@Service
public class BackupService {
    public static final String BACKUP = "backup";
    static final String RESTORE = "restore";

    /** @param automatic do lịch gửi */
    record BackupInput(boolean automatic) {}

    record RestoreInput(long backup) {}

    private final BackupRepository backups;
    private final BackupFiles files;
    private final GraphCatalog graphs;
    private final GraphLifecycle lifecycle;
    private final GraphSnapshots snapshots;
    private final GraphStores stores;
    private final BackgroundTasks tasks;
    private final TransactionTemplate transaction;

    BackupService(
            BackupRepository backups,
            BackupFiles files,
            GraphCatalog graphs,
            GraphLifecycle lifecycle,
            GraphSnapshots snapshots,
            GraphStores stores,
            BackgroundTasks tasks,
            TransactionTemplate transaction) {
        this.backups = backups;
        this.files = files;
        this.graphs = graphs;
        this.lifecycle = lifecycle;
        this.snapshots = snapshots;
        this.stores = stores;
        this.tasks = tasks;
        this.transaction = transaction;
    }

    public Page<Backup> page(String space, String graph, Paging paging) {
        long total = backups.count(space, graph);
        return Page.of(
                backups.page(space, graph, paging.all() ? total : paging.size(), paging.offset()), total, paging);
    }

    public Backup get(String space, long id) {
        return backups.findBySpaceAndId(space, id).orElseThrow(() -> missing("Không có bản sao lưu %d", id));
    }

    public Path file(Backup backup) {
        return files.file(backup);
    }

    public Task start(Graph graph, boolean automatic) {
        return tasks.submit(
                graph,
                BACKUP,
                (automatic ? "Sao lưu theo lịch" : "Sao lưu") + " '" + graph.nickname() + "'",
                new BackupInput(automatic));
    }

    public Task startCompact(Graph graph) {
        return tasks.submit(graph, BackupTasks.COMPACT, "Dọn kho của '" + graph.nickname() + "'", Map.of());
    }

    @Transactional
    public Task startRestore(Backup backup, String name, String nickname, boolean replace) {
        files.manifest(files.file(backup));
        String target = name == null || name.isBlank() ? backup.graph() : name;
        Graph graph = graphs.list(backup.space()).stream()
                .filter(known -> known.name().equals(target))
                .findFirst()
                .orElse(null);
        if (graph == null) {
            graph = lifecycle.create(
                    backup.space(),
                    target,
                    nickname == null || nickname.isBlank() ? backup.nickname() : nickname,
                    null);
        } else if (!replace) {
            throw conflict("Đã có đồ thị '%s'. Khôi phục vào đó sẽ thay hết dữ liệu đang có", target);
        }
        return tasks.submit(
                graph,
                RESTORE,
                "Khôi phục '" + graph.nickname() + "' từ " + backup.title(),
                new RestoreInput(backup.id()));
    }

    Backup create(long graphId, boolean automatic, IntConsumer progress) throws IOException, InterruptedException {
        Path data = stores.temporary();
        try {
            Snapshot snapshot = snapshots.capture(graphId, data, progress);
            Partial partial = files.write(snapshot.manifest(), snapshot.schema(), data, progress);
            return save(partial, snapshot.manifest(), automatic);
        } finally {
            FileSystemUtils.deleteRecursively(data);
        }
    }

    /** Nhận bản sao lưu lấy từ máy chủ khác. Nó thuộc về không gian này, dù trước đây ở đâu. */
    public Backup upload(String space, InputStream in) throws IOException {
        graphs.checkSpace(space);
        Partial partial = files.receive(in);
        Manifest from = files.manifest(partial.path());
        return save(
                partial, new Manifest(space, from.graph(), from.nickname(), from.createdAt(), from.variables()), false);
    }

    private Backup save(Partial partial, Manifest manifest, boolean automatic) throws IOException {
        try {
            Backup backup = transaction.execute(_ -> {
                try {
                    Backup saved = backups.save(new Backup(
                            null,
                            manifest.space(),
                            manifest.graph(),
                            manifest.nickname(),
                            partial.name(),
                            Files.size(partial.path()),
                            automatic,
                            CurrentUser.name(),
                            manifest.createdAt()));
                    files.keep(partial);
                    return saved;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
            return backup;
        } finally {
            Files.deleteIfExists(partial.path());
        }
    }

    /** Dữ liệu cũ còn nguyên cho tới khi dữ liệu mới đã mở được và schema mới đã ghi xong. */
    Graph restore(long graphId, long backupId, IntConsumer progress) throws IOException {
        Backup backup = backups.findById(backupId).orElseThrow(() -> missing("Bản sao lưu này vừa bị xóa"));
        Path file = files.file(backup);
        Snapshot snapshot = new Snapshot(files.manifest(file), files.schema(file));
        Path data = stores.temporary();
        try {
            files.extract(file, data, progress);
            return snapshots.replace(graphId, snapshot, data);
        } finally {
            FileSystemUtils.deleteRecursively(data);
        }
    }

    @Transactional
    public void delete(Backup backup) {
        backups.deleteById(backup.id());
        deleteLater(backup);
    }

    /** Bỏ những bản do lịch tạo đã quá cũ. */
    @Transactional
    public void deleteOld(Backup newest, int keep) {
        backups.old(newest.space(), newest.graph(), keep).forEach(this::delete);
    }

    /** File chỉ mất sau khi dòng trong SQL đã chắc chắn mất. */
    private void deleteLater(Backup backup) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                files.delete(files.file(backup));
            }
        });
    }

    @EventListener
    void onSpaceDeleted(SpaceDeleted event) {
        long count = backups.count(event.space(), "");
        check(count == 0, "Không gian còn %d bản sao lưu, hãy tải về hoặc xóa trước", count);
    }
}
