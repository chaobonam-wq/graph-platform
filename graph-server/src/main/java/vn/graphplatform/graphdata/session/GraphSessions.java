package vn.graphplatform.graphdata.session;

import static vn.graphplatform.shared.error.DomainException.forbidden;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongConsumer;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.outbox.ChangeRecorder;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.storage.CurrentStore;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.error.StoreException;
import vn.graphplatform.store.model.Table;

/**
 * Cửa vào của mọi việc đọc và ghi đỉnh, cạnh. Quyền của người hiện tại được áp ở đây, nên không câu truy vấn hay thuật
 * toán nào thấy hoặc sửa được thứ họ không có quyền.
 */
@Component
public class GraphSessions implements GraphDataService {
    private static final int BATCH = 500;
    private static final int EDGES_AT_ONCE = 1000;
    private static final int ATTEMPTS = 20;

    /** Kho hoặc schema vừa đổi nên phải làm lại từ đầu. */
    private static final class Outdated extends RuntimeException {
        Outdated() {
            super(null, null, false, false);
        }
    }

    private final GraphStoreAccess storage;
    private final SchemaCatalog schemas;
    private final PermissionService permissions;
    private final CurrentStore stores;

    GraphSessions(GraphStoreAccess storage, SchemaCatalog schemas, PermissionService permissions, CurrentStore stores) {
        this.storage = storage;
        this.schemas = schemas;
        this.permissions = permissions;
        this.stores = stores;
    }

    @Override
    public <T> T read(Graph graph, Function<GraphReadSession, T> work) {
        return reading(graph, work);
    }

    @Override
    public <T> T write(Graph graph, Function<GraphWriteSession, T> work) {
        return writing(graph, work);
    }

    /** Như {@link #read}, cho những phần trong miền cần đọc thẳng các dòng của kho. */
    public <T> T reading(Graph graph, Function<? super ReadSession, T> work) {
        Access access = access(graph);
        for (int attempt = 1; ; attempt++) {
            Graph now = stores.graph(graph);
            try {
                // Chụp dữ liệu trước rồi mới lấy schema, nên schema không bao giờ cũ hơn dữ liệu đọc được.
                return storage.store(now)
                        .read(reader -> work.apply(new ReadSession(
                                ReadContext.of(reader, schemas.of(stores.graph(graph)), access, now.readOlap()))));
            } catch (StoreException e) {
                if (attempt == ATTEMPTS || stores.graph(graph).store().equals(now.store())) {
                    throw e;
                }
            }
        }
    }

    /** Như {@link #write}, cho những phần trong miền cần ghi thẳng các dòng của kho. */
    public <T> T writing(Graph graph, Function<? super WriteSession, T> work) {
        Access access = access(graph);
        for (int attempt = 1; ; attempt++) {
            Graph now = stores.graph(graph);
            try {
                GraphStore store = storage.store(now);
                long version = schemas.of(now).version();
                // Đổi phiên bản phải chờ mọi lần ghi đang chạy, nên chỉ làm khi thật sự có bản mới.
                if (store.schemaVersion() < version) {
                    store.useSchema(version);
                }
                return store.write(tx -> {
                    Graph latest = stores.graph(graph);
                    Schema schema = schemas.of(latest);
                    // Mọi lần ghi cùng lúc phải theo cùng một schema, nếu không người giữ bản cũ sẽ làm mất thuộc tính
                    // hoặc dòng chỉ mục mà người giữ bản mới vừa thêm.
                    if (!latest.store().equals(now.store()) || schema.version() != store.schemaVersion()) {
                        throw new Outdated();
                    }
                    WriteSession session =
                            new WriteSession(tx, ReadContext.of(tx, schema, access, now.readOlap()), recorder(latest));
                    T result = work.apply(session);
                    session.finish();
                    return result;
                });
            } catch (Outdated e) {
                if (attempt == ATTEMPTS) {
                    throw new IllegalStateException("Schema đổi liên tục nên chưa ghi được", e);
                }
            } catch (StoreException e) {
                if (attempt == ATTEMPTS || stores.graph(graph).store().equals(now.store())) {
                    throw e;
                }
            }
        }
    }

    @Override
    public boolean removeVertex(Graph graph, Object id) {
        while (true) {
            boolean many = read(
                            graph,
                            view -> view.edges(id, Direction.BOTH, List.of())
                                    .limit(EDGES_AT_ONCE + 1)
                                    .count())
                    > EDGES_AT_ONCE;
            if (!many) {
                return write(graph, editor -> editor.removeVertex(id));
            }
            writing(graph, editor -> editor.removeEdgesBefore(id, EDGES_AT_ONCE));
        }
    }

    /**
     * Chạy qua một đoạn khóa theo từng đợt, để việc dài không giữ lock và ảnh chụp quá lâu.
     *
     * @param done được báo tổng số khóa đã qua sau mỗi đợt
     */
    public void batches(
            Graph graph, Table table, byte[] from, byte[] to, LongConsumer done, Consumer<List<byte[]>> work) {
        byte[] at = from;
        long count = 0;
        while (true) {
            byte[] start = at;
            List<byte[]> keys = reading(
                    graph,
                    view -> RowScanner.scan(view.rows(), table, start, to)
                            .limit(BATCH)
                            .map(RowScanner.Entry::key)
                            .toList());
            if (keys.isEmpty()) {
                return;
            }
            work.accept(keys);
            count += keys.size();
            done.accept(count);
            // Khóa đứng ngay sau khóa cuối cùng là chính nó thêm một byte 0.
            at = Arrays.copyOf(keys.getLast(), keys.getLast().length + 1);
        }
    }

    private static ChangeRecorder recorder(Graph graph) {
        return graph.changes() == Changes.OFF ? null : new ChangeRecorder(graph.changes() == Changes.FULL);
    }

    private Access access(Graph graph) {
        Access access = permissions.on(graph.space(), graph.name());
        if (!access.any()) {
            throw forbidden("Bạn không có quyền xem đồ thị này");
        }
        return access;
    }
}
