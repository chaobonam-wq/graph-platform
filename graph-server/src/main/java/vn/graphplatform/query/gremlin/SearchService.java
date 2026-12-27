package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.structure.service.Service;
import org.apache.tinkerpop.gremlin.structure.service.Service.ServiceFactory;
import org.apache.tinkerpop.gremlin.structure.util.CloseableIterator;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;

/**
 * Tìm đỉnh theo từ, dùng chỉ mục SEARCH: {@code g.call('search', ['label': 'người', 'key': 'tên', 'text': 'nguyen'])}.
 * Gremlin không có phép so sánh nào nghĩa là "chứa các từ này", nên phần này dùng chỗ TinkerPop dành sẵn để thêm chức
 * năng riêng: bước call().
 */
final class SearchService implements ServiceFactory<Vertex, Vertex>, Service<Vertex, Vertex> {
    static final String NAME = "search";

    private final GremlinGraph graph;

    SearchService(GremlinGraph graph) {
        this.graph = graph;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public Map describeParams() {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("label", "loại đỉnh");
        parameters.put("key", "thuộc tính cần tìm trong đó");
        parameters.put("text", "các từ cần tìm");
        return parameters;
    }

    @Override
    public Set<Type> getSupportedTypes() {
        return Set.of(Type.Start);
    }

    @Override
    public Type getType() {
        return Type.Start;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public Service<Vertex, Vertex> createService(boolean start, Map parameters) {
        check(start, "Bước call('search', …) phải đứng ngay sau g");
        return this;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public CloseableIterator<Vertex> execute(ServiceCallContext context, Map parameters) {
        Condition words = new Condition(text(parameters, "key"), Operator.SEARCH, text(parameters, "text"));
        graph.data.schema().property(words.property());
        return CloseableIterator.of(
                graph.searchVertices(new Search(List.of(text(parameters, "label")), List.of(words)), any -> true));
    }

    private static String text(Map<?, ?> parameters, String name) {
        if (parameters.get(name) instanceof String text && !text.isBlank()) {
            return text;
        }
        throw bad(
                "call('search', …) cần '%s', ví dụ g.call('search', ['label': 'người', "
                        + "'key': 'tên', 'text': 'nguyễn'])",
                name);
    }

    @Override
    public void close() {}
}
