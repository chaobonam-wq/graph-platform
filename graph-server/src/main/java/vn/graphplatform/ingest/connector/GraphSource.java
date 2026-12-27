package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;

/**
 * Một loại đỉnh hoặc loại cạnh của đồ thị khác trong cùng không gian. Chỉ đọc được những gì người chạy có quyền xem.
 */
@Component
public class GraphSource implements Source<GraphSource.Config> {
    private static final int PART = 500;
    static final String ID = "~id";
    static final String FROM = "~from";
    static final String TO = "~to";

    /** @param edges đọc một loại cạnh, không phải loại đỉnh */
    public record Config(String graph, boolean edges, String label) {}

    private final GraphCatalog services;
    private final GraphDataService graphs;

    GraphSource(GraphCatalog services, GraphDataService graphs) {
        this.services = services;
        this.graphs = graphs;
    }

    @Override
    public Type type() {
        return Type.GRAPH;
    }

    @Override
    public Class<Config> config() {
        return Config.class;
    }

    @Override
    public void validate(String space, Config config) {
        check(config.graph() != null && !config.graph().isBlank(), "Chưa chọn đồ thị");
        check(config.label() != null && !config.label().isBlank(), "Chưa chọn loại đỉnh hoặc loại cạnh");
        graphs.read(services.get(space, config.graph()), view -> label(view.schema(), config));
    }

    @Override
    public RowReader open(String space, Config config, String password, Part part) {
        return new Reader(services.get(space, config.graph()), config, part);
    }

    private static Label label(Schema schema, Config config) {
        return config.edges() ? schema.edgeLabel(config.label()) : schema.vertexLabel(config.label());
    }

    /** Khóa chính của đỉnh ở một đầu cạnh, để tìm lại đỉnh đó ở đồ thị khác. */
    private static List<String> keys(Schema schema, String vertexLabel) {
        return schema.vertexLabel(vertexLabel).primaryKeys();
    }

    /** Chỗ đang đọc là ID của đỉnh hoặc cạnh cuối cùng. */
    private final class Reader implements RowReader {
        private final Graph graph;
        private final Config config;
        private final Part part;
        private final List<String> columns = new ArrayList<>();
        private String position;
        /** ID cuối cùng của đoạn đang có trong tay. */
        private String taken;

        private Iterator<SourceRow> rows;

        Reader(Graph graph, Config config, Part part) {
            this.graph = graph;
            this.config = config;
            this.part = part;
            position = taken = part.from();
            graphs.read(graph, view -> {
                Label label = label(view.schema(), config);
                columns.add(ID);
                if (label instanceof EdgeLabel edge) {
                    ends(view.schema(), edge);
                }
                label.properties().stream().map(Property::name).forEach(columns::add);
                return null;
            });
            take();
        }

        private void ends(Schema schema, EdgeLabel edge) {
            columns.add(FROM);
            keys(schema, edge.sourceLabel()).forEach(key -> columns.add(FROM + "." + key));
            columns.add(TO);
            keys(schema, edge.targetLabel()).forEach(key -> columns.add(TO + "." + key));
        }

        private void take() {
            rows = graphs.read(graph, view -> {
                        List<Element> elements = view.slice(label(view.schema(), config), taken, part.to(), PART);
                        if (!elements.isEmpty()) {
                            taken = elements.getLast().id().toString();
                        }
                        return elements.stream()
                                .map(element -> row(view, element))
                                .toList();
                    })
                    .iterator();
        }

        private SourceRow row(GraphReadSession view, Element element) {
            Map<String, Object> values = new LinkedHashMap<>();
            values.put(ID, element.id().toString());
            if (element instanceof Edge edge) {
                end(view, FROM, edge.source(), edge.sourceLabel(), values);
                end(view, TO, edge.target(), edge.targetLabel(), values);
            }
            values.putAll(element.properties());
            return SourceRow.of(element.id().toString(), values);
        }

        private void end(GraphReadSession view, String name, Object id, String label, Map<String, Object> values) {
            values.put(name, id.toString());
            List<String> keys = keys(view.schema(), label);
            if (keys.isEmpty()) {
                return;
            }
            Vertex vertex = view.vertex(id);
            keys.forEach(key -> values.put(
                    name + "." + key,
                    vertex == null ? null : vertex.properties().get(key)));
        }

        @Override
        public List<String> columns() {
            return columns;
        }

        @Override
        public SourceRow next() {
            if (!rows.hasNext()) {
                take();
            }
            if (!rows.hasNext()) {
                return null;
            }
            SourceRow sourceRow = rows.next();
            position = sourceRow.place();
            return sourceRow;
        }

        @Override
        public String position() {
            return position;
        }

        @Override
        public void close() {
            // Mỗi đoạn đọc trong một ảnh chụp riêng nên không giữ gì cả.
        }
    }
}
