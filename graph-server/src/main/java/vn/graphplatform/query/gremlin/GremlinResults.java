package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.check;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.tinkerpop.gremlin.process.traversal.Path;
import org.apache.tinkerpop.gremlin.process.traversal.util.TraversalExplanation;
import org.apache.tinkerpop.gremlin.structure.Property;
import org.apache.tinkerpop.gremlin.structure.T;
import vn.graphplatform.execution.session.ExecutionBudget;
import vn.graphplatform.schema.model.Values;

/** Đổi kết quả của TinkerPop thành những kiểu mà miền query trình bày được. */
final class GremlinResults {
    private static final int LARGEST = 1_000_000;

    private final ExecutionBudget executionBudget;
    private int values;

    GremlinResults(ExecutionBudget executionBudget) {
        this.executionBudget = executionBudget;
    }

    Object plain(Object value) {
        check(++values <= LARGEST, "Kết quả có hơn %d giá trị, hãy thu hẹp câu hỏi", LARGEST);
        executionBudget.step();
        return switch (value) {
            case null -> null;
            case GremlinVertex vertex -> vertex.data();
            case GremlinEdge edge -> edge.data();
            case Path path -> new vn.graphplatform.query.model.Path(plain(path.objects()), path.labels());
            case Property<?> property -> {
                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put("key", property.key());
                pair.put("value", plain(property.value()));
                yield pair;
            }
            case Map<?, ?> map -> plain(map);
            case Map.Entry<?, ?> entry -> {
                Map<String, Object> single = new LinkedHashMap<>();
                single.put(name(entry.getKey()), plain(entry.getValue()));
                yield single;
            }
            case Collection<?> items -> plain(items);
            case TraversalExplanation _ -> value.toString().lines().toList();
            case OffsetDateTime _ -> GremlinGraph.stored(value);
            case String _, Number _, Boolean _, UUID _, byte[] _ -> value;
            default -> value.toString();
        };
    }

    private List<Object> plain(Collection<?> items) {
        List<Object> list = new ArrayList<>();
        // Không dùng stream(): BulkSet của TinkerPop chỉ lặp lại đủ số lần khi duyệt bằng iterator.
        for (Object item : items) {
            list.add(plain(item));
        }
        return list;
    }

    private Map<String, Object> plain(Map<?, ?> map) {
        Map<String, Object> named = new LinkedHashMap<>();
        map.forEach((key, value) -> {
            String name = name(key);
            // elementMap() có thể gặp thuộc tính tên id, trùng với khóa T.id.
            while (named.containsKey(name)) {
                name = "properties." + name;
            }
            named.put(name, plain(value));
        });
        return named;
    }

    /** Khóa của Map trong JSON phải là chữ, còn trong Gremlin có thể là cả một đỉnh. */
    private String name(Object key) {
        return switch (key) {
            case T token -> token.name();
            case GremlinVertex vertex -> String.valueOf(Values.show(vertex.id()));
            case GremlinEdge edge -> edge.id().toString();
            case null, default -> String.valueOf(plain(key));
        };
    }
}
