package vn.graphplatform.graphdata;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.session.ReadSession;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.graphdata.storage.ElementRows;
import vn.graphplatform.graphdata.storage.ElementRows.Row;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.application.SchemaService;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.task.api.BackgroundTasks;

/** Đồ dùng chung cho kiểm thử đỉnh và cạnh. */
@Component
public class Fixture {
    public static final String SCHEMA = """
            schema.propertyKey('tên').asText().create();
            schema.propertyKey('tuổi').asInt().create();
            schema.propertyKey('thành phố').asText().create();
            schema.propertyKey('điện thoại').asText().create();
            schema.propertyKey('thẻ').asText().valueSet().create();
            schema.propertyKey('ngày').asDate().create();
            schema.propertyKey('tiền').asLong().create();
            schema.vertexLabel('người').properties('tên', 'tuổi', 'thành phố', 'điện thoại', 'thẻ').primaryKeys('tên')
                  .nullableKeys('tuổi', 'thành phố', 'điện thoại', 'thẻ').create();
            schema.vertexLabel('công ty').useCustomizeStringId().properties('tên').nullableKeys('tên').create();
            schema.vertexLabel('ghi chú').useAutomaticId().properties('tên').nullableKeys('tên').create();
            schema.edgeLabel('quen').link('người', 'người').properties('ngày').nullableKeys('ngày').create();
            schema.edgeLabel('chuyển tiền').link('người', 'người').multiTimes().properties('ngày', 'tiền').sortKeys('ngày').create();
            schema.edgeLabel('gắn với').asBase().create();
            schema.edgeLabel('làm ở').withBase('gắn với').link('người', 'công ty').create();
            schema.edgeLabel('nghỉ ở').withBase('gắn với').link('người', 'công ty').create();
            schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create();
            schema.indexLabel('theo_thành_phố_tuổi').onV('người').by('thành phố', 'tuổi').shard().create();
            schema.indexLabel('theo_thẻ').onV('người').by('thẻ').secondary().create();
            schema.indexLabel('tìm_tên').onV('người').by('tên').search().create();
            schema.indexLabel('một_số_điện_thoại').onV('người').by('điện thoại').unique().create();
            schema.indexLabel('theo_tiền').onE('chuyển tiền').by('tiền').range().create();
            """;

    public final GraphCatalog graphs;
    public final GraphLifecycle lifecycle;
    public final GraphSettings settings;
    public final SchemaService schemas;
    public final GraphSessions data;
    public final BackgroundTasks tasks;

    public Fixture(
            GraphCatalog graphs,
            GraphLifecycle lifecycle,
            GraphSettings settings,
            SchemaService schemas,
            GraphSessions data,
            BackgroundTasks tasks) {
        this.graphs = graphs;
        this.lifecycle = lifecycle;
        this.settings = settings;
        this.schemas = schemas;
        this.data = data;
        this.tasks = tasks;
    }

    public Graph graph(String script) {
        Graph graph = lifecycle.create(
                "DEFAULT", "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        if (script != null) {
            schemas.run(graph, script);
        }
        return graph;
    }

    /** Schema mới nhất. Biến {@code graph} trong kiểm thử được lấy từ lúc tạo nên phiên bản của nó đã cũ. */
    public Schema schema(Graph graph) {
        return schemas.of(graphs.find(graph.id()).orElseThrow());
    }

    public Vertex person(Graph graph, String name, Map<String, ?> more) {
        Map<String, Object> properties = new HashMap<>(more);
        properties.put("tên", name);
        return data.write(graph, editor -> editor.addVertex("người", null, properties));
    }

    public List<String> names(Graph graph, Condition... conditions) {
        return data.reading(
                graph,
                view -> view.vertices(Search.label("người", conditions))
                        .map(vertex -> (String) vertex.properties().get("tên"))
                        .sorted()
                        .toList());
    }

    public void awaitTasks(Graph graph) {
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (tasks.busy(graph)) {
            assertThat(System.nanoTime()).as("tác vụ chạy quá lâu").isLessThan(deadline);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Mọi dòng của một bảng. */
    public static Stream<RowScanner.Entry> rows(ReadSession view, Table table) {
        return RowScanner.scan(view.rows(), table, new byte[0], null);
    }

    /** Tính lại mọi dòng phải có từ hai bảng chính, rồi so với những gì đang nằm trong bảy bảng. */
    public void assertConsistent(Graph graph) {
        data.reading(graph, view -> {
            Schema schema = view.schema();
            SortedMap<Row, byte[]> actual = new TreeMap<>();
            SortedMap<Row, byte[]> expected = new TreeMap<>();
            for (Table table : Table.values()) {
                if (table == Table.NOTE || table == Table.CHANGE) {
                    continue;
                }
                rows(view, table).forEach(entry -> actual.put(new Row(table, entry.key()), entry.value()));
            }
            actual.forEach((row, content) -> {
                if (row.table() == Table.VERTEX) {
                    expected.putAll(ElementRows.of(schema, ElementCodec.vertex(schema, row.key(), content)));
                }
                if (row.table() != Table.OUT) {
                    return;
                }
                StoredElement stored = ElementCodec.edge(schema, row.key(), content, false);
                expected.putAll(ElementRows.of(schema, stored));
                Edge edge = (Edge) stored.element();
                for (Object end : List.of(edge.source(), edge.target())) {
                    assertThat(actual.containsKey(new Row(Table.VERTEX, ElementCodec.vertexKey(end))))
                            .as("cạnh có đủ hai đầu")
                            .isTrue();
                }
            });
            assertThat(text(actual)).as("mọi dòng trong bảy bảng").isEqualTo(text(expected));
            return null;
        });
    }

    private static List<String> text(SortedMap<Row, byte[]> rows) {
        HexFormat hex = HexFormat.of();
        return rows.entrySet().stream()
                .map(row -> row.getKey().table() + " "
                        + hex.formatHex(row.getKey().key()) + " = " + hex.formatHex(row.getValue()))
                .toList();
    }
}
