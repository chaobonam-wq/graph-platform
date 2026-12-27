package vn.graphplatform.graphdata.application;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.api.GraphDetail;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.session.ReadSession;
import vn.graphplatform.graphdata.storage.CurrentStore;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.model.Table;

/** Đếm đỉnh và cạnh. */
@Component
public class GraphStatistics implements GraphDetail {
    /** Đếm tối đa chừng này rồi dừng, để đồ thị lớn không bắt người xem chờ lâu. */
    private static final long LIMIT = 1_000_000;
    /** Đồ thị cỡ này đếm hết chỉ mất vài chục phần nghìn giây, nên danh sách đồ thị cũng đếm thật. */
    private static final long SMALL = 100_000;

    /**
     * @param vertices số đỉnh theo từng loại
     * @param approximate true nếu đã dừng ở giới hạn nên con số thật còn lớn hơn
     */
    public record Counts(
            Map<String, Long> vertices, Map<String, Long> edges, boolean approximate, long limit, LocalDateTime time) {
        public long vertexCount() {
            return vertices.values().stream().mapToLong(Long::longValue).sum();
        }

        public long edgeCount() {
            return edges.values().stream().mapToLong(Long::longValue).sum();
        }
    }

    /** Kết quả đếm đầy đủ của một kho lúc nó ở phiên bản {@code version}. */
    private record Known(long version, Counts counts) {}

    private final GraphSessions graphs;
    private final PermissionService permissions;
    private final CurrentStore stores;
    /** Khóa là chính kho, nên kho bị thay hay bị đóng thì kết quả cũ tự mất theo. */
    private final Map<GraphStore, Known> known = Collections.synchronizedMap(new WeakHashMap<>());

    GraphStatistics(GraphSessions graphs, PermissionService permissions, CurrentStore stores) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.stores = stores;
    }

    /** Đếm những loại mà người này được xem. Dữ liệu chưa đổi từ lần đếm trước thì dùng lại số cũ. */
    public Counts count(Graph graph) {
        if (!whole(graph)) {
            return scan(graph);
        }
        GraphStore store = stores.of(graph);
        // Hỏi phiên bản trước khi đếm: có ai ghi trong lúc đếm thì kết quả bị coi là cũ, chứ không bị coi nhầm là mới.
        long version = store.version();
        Counts last = remembered(store, version);
        if (last != null) {
            return last;
        }
        Counts counts = scan(graph);
        known.put(store, new Known(version, counts));
        return counts;
    }

    private Counts remembered(GraphStore store, long version) {
        Known last = known.get(store);
        return last != null && last.version() == version ? last.counts() : null;
    }

    /** Người này được xem mọi thứ trong đồ thị. Số của họ đúng cho mọi người như họ. */
    private boolean whole(Graph graph) {
        return permissions.on(graph.space(), graph.name()).whole(Action.READ);
    }

    private Counts scan(Graph graph) {
        return graphs.reading(graph, view -> {
            Map<String, Long> vertices = new LinkedHashMap<>();
            Map<String, Long> edges = new LinkedHashMap<>();
            long left = LIMIT;
            for (Label label : view.schema().vertexLabels()) {
                left -= count(view, label, vertices, left);
            }
            for (EdgeLabel label : view.schema().edgeLabels()) {
                if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                    left -= count(view, label, edges, left);
                }
            }
            return new Counts(vertices, edges, left == 0, LIMIT, LocalDateTime.now());
        });
    }

    /** Dung lượng tính bằng KB, là đơn vị giao diện dùng. */
    public long storage(Graph graph) {
        return Math.ceilDiv(stores.of(graph).bytes(), 1024);
    }

    /** Danh sách đồ thị cần số ngay, nên đồ thị lớn thì chỉ ước lượng. */
    @Override
    public void describe(Graph graph, Map<String, Object> detail) {
        GraphStore store = stores.of(graph);
        detail.put("storage", storage(graph));
        // Số ước lượng gồm cả những loại người này không được xem.
        if (!whole(graph) || store.estimate(Table.LABEL) <= SMALL || remembered(store, store.version()) != null) {
            Counts counts = count(graph);
            detail.put(
                    "statistic",
                    Map.of(
                            "vertex",
                            counts.vertexCount(),
                            "edge",
                            counts.edgeCount(),
                            "approximate",
                            counts.approximate()));
        } else {
            detail.put(
                    "statistic",
                    Map.of(
                            "vertex",
                            store.estimate(Table.VERTEX),
                            "edge",
                            store.estimate(Table.OUT),
                            "approximate",
                            true));
        }
    }

    private static long count(ReadSession view, Label label, Map<String, Long> counts, long limit) {
        long count = view.count(label, limit);
        counts.put(label.name(), count);
        return count;
    }
}
