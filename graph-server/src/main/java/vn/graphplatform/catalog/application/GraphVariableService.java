package vn.graphplatform.catalog.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.api.GraphVariables;
import vn.graphplatform.catalog.domain.GraphVariable;
import vn.graphplatform.catalog.event.GraphCloned;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.persistence.GraphVariableRepository;
import vn.graphplatform.catalog.version.GraphVersion;

/**
 * Biến tự đặt gắn với đồ thị, ví dụ người phụ trách hay ngày nhập dữ liệu gần nhất. Không phải đỉnh, không phải cạnh.
 */
@Service
public class GraphVariableService implements GraphVariables {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int LONGEST_NAME = 128;
    private static final int LONGEST_VALUE = 64 * 1024;
    private static final int MOST = 1000;

    private final GraphVariableRepository variables;
    private final GraphVersion versions;

    GraphVariableService(GraphVariableRepository variables, GraphVersion versions) {
        this.variables = variables;
        this.versions = versions;
    }

    @Override
    public Map<String, Object> all(Graph graph) {
        Map<String, Object> all = new LinkedHashMap<>();
        variables
                .findByGraphIdOrderByName(graph.id())
                .forEach(one -> all.put(one.name(), JSON.readValue(one.content(), Object.class)));
        return all;
    }

    @Override
    public Object get(Graph graph, String name) {
        return JSON.readValue(find(graph, name).content(), Object.class);
    }

    @Transactional
    @Override
    public void put(Graph graph, String name, Object value) {
        check(
                !name.isBlank() && name.length() <= LONGEST_NAME,
                "Tên biến không được để trống và dài tối đa %d ký tự",
                LONGEST_NAME);
        check(value != null, "Biến '%s' chưa có giá trị", name);
        String content = JSON.writeValueAsString(value);
        check(content.length() <= LONGEST_VALUE, "Giá trị của biến '%s' dài quá %d ký tự", name, LONGEST_VALUE);
        versions.nextVersion(graph.id());
        Long id = variables
                .findByGraphIdAndName(graph.id(), name)
                .map(GraphVariable::id)
                .orElse(null);
        check(id != null || variables.countByGraphId(graph.id()) < MOST, "Mỗi đồ thị có tối đa %d biến", MOST);
        variables.save(new GraphVariable(id, graph.id(), name, content));
    }

    @Transactional
    @Override
    public void delete(Graph graph, String name) {
        variables.deleteById(find(graph, name).id());
    }

    @Transactional
    @Override
    public void replace(Graph graph, Map<String, Object> values) {
        variables.deleteByGraph(graph.id());
        values.forEach((name, value) -> put(graph, name, value));
    }

    @EventListener
    void onGraphCloned(GraphCloned event) {
        variables.saveAll(variables.findByGraphIdOrderByName(event.source().id()).stream()
                .map(one -> new GraphVariable(null, event.copy().id(), one.name(), one.content()))
                .toList());
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        variables.deleteByGraph(event.graph().id());
    }

    private GraphVariable find(Graph graph, String name) {
        return variables.findByGraphIdAndName(graph.id(), name).orElseThrow(() -> missing("Không có biến '%s'", name));
    }
}
