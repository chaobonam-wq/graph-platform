package vn.graphplatform.operations.backup.application;

import static vn.graphplatform.shared.error.DomainException.conflict;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.function.IntConsumer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.catalog.api.GraphVariables;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.catalog.version.GraphVersion;
import vn.graphplatform.operations.backup.application.BackupFiles.Manifest;
import vn.graphplatform.schema.api.SchemaCopies;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.task.api.BackgroundTasks;

/** Chụp cả một đồ thị ở đúng một thời điểm, và đặt lại một đồ thị theo bản đã chụp. */
@Component
class GraphSnapshots {
    /** Đang dựng chỉ mục thì schema chưa ổn định, chờ tối đa chừng này lần, mỗi lần một giây. */
    private static final int PATIENCE = 600;

    /** Mọi thứ của đồ thị trừ các file của kho, vốn nằm trong một thư mục riêng. */
    record Snapshot(Manifest manifest, String schema) {}

    private final GraphStoreAccess storage;
    private final GraphVersion versions;
    private final GraphVariables variables;
    private final SchemaCopies schemas;
    private final BackgroundTasks tasks;
    private final TransactionTemplate transaction;

    GraphSnapshots(
            GraphStoreAccess storage,
            GraphVersion versions,
            GraphVariables variables,
            SchemaCopies schemas,
            BackgroundTasks tasks,
            TransactionTemplate transaction) {
        this.storage = storage;
        this.versions = versions;
        this.variables = variables;
        this.schemas = schemas;
        this.tasks = tasks;
        this.transaction = transaction;
    }

    /**
     * Giữ đồ thị để schema không đổi, rồi chép schema và kho của cùng một thời điểm. Kho được chép bằng liên kết cứng
     * nên gần như không tốn thời gian.
     *
     * @param data thư mục nhận các file của kho
     */
    Snapshot capture(long graphId, Path data, IntConsumer progress) throws InterruptedException {
        for (int attempt = 1; ; attempt++) {
            try {
                return transaction.execute(_ -> {
                    Graph graph = versions.nextVersion(graphId);
                    String schema = schemas.export(graph);
                    Manifest manifest = new Manifest(
                            graph.space(), graph.name(), graph.nickname(), LocalDateTime.now(), variables.all(graph));
                    storage.store(graph).copyTo(data);
                    return new Snapshot(manifest, schema);
                });
            } catch (DomainException e) {
                if (e.code() != ErrorCode.CONFLICT || attempt == PATIENCE) {
                    throw e;
                }
                progress.accept(0);
                Thread.sleep(1000);
            }
        }
    }

    /** Thay toàn bộ dữ liệu, schema và biến của đồ thị. Hỏng giữa chừng thì đồ thị vẫn như cũ. */
    Graph replace(long graphId, Snapshot snapshot, Path data) {
        return transaction.execute(_ -> {
            Graph graph = versions.nextVersion(graphId);
            if (tasks.busy(graph)) {
                throw conflict("Đồ thị đang dựng hoặc dọn chỉ mục, hãy đợi xong rồi khôi phục lại");
            }
            Graph replaced = storage.replace(graph, data);
            schemas.restore(replaced, snapshot.schema());
            variables.replace(replaced, snapshot.manifest().variables());
            return replaced;
        });
    }
}
