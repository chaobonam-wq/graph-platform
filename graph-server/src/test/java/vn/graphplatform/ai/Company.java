package vn.graphplatform.ai;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.api.SchemaCatalog;

/** Đồ thị nhỏ cho kiểm thử AI: vài người, vài công ty. */
@Component
public class Company {
    private static final String SCHEMA = """
            schema.propertyKey('tên').asText().create();
            schema.propertyKey('tuổi').asInt().create();
            schema.propertyKey('giới_thiệu').asText().create();
            schema.propertyKey('ngành').asText().create();
            schema.propertyKey('vai_trò').asText().create();
            schema.vertexLabel('người').usePrimaryKeyId().properties('tên', 'tuổi', 'giới_thiệu').primaryKeys('tên').nullableKeys('tuổi', 'giới_thiệu').create();
            schema.vertexLabel('công_ty').usePrimaryKeyId().properties('tên', 'ngành').primaryKeys('tên').nullableKeys('ngành').create();
            schema.vertexLabel('ghi_chú').useAutomaticId().properties('giới_thiệu').create();
            schema.vertexLabel('hợp_đồng').useCustomizeStringId().properties('ngành').nullableKeys('ngành').create();
            schema.edgeLabel('làm_ở').link('người', 'công_ty').properties('vai_trò').nullableKeys('vai_trò').create();
            schema.edgeLabel('quen').link('người', 'người').create();
            schema.indexLabel('người_tuổi').onV('người').by('tuổi').range().create();
            schema.indexLabel('người_giới_thiệu').onV('người').by('giới_thiệu').search().create();
            """;

    private final GraphLifecycle lifecycle;
    private final SchemaCatalog schemas;
    private final GraphDataService data;

    public Company(GraphLifecycle lifecycle, SchemaCatalog schemas, GraphDataService data) {
        this.lifecycle = lifecycle;
        this.schemas = schemas;
        this.data = data;
    }

    public Graph create() {
        Graph graph = lifecycle.create(
                "DEFAULT", "ai" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        schemas.run(graph, SCHEMA);
        data.write(graph, editor -> {
            Object an = editor.addVertex(
                            "người",
                            null,
                            Map.of("tên", "Nguyễn Văn An", "tuổi", 30, "giới_thiệu", "Kỹ sư phần mềm, thích leo núi"))
                    .id();
            Object binh = editor.addVertex(
                            "người", null, Map.of("tên", "Trần Thị Bình", "tuổi", 25, "giới_thiệu", "Kế toán trưởng"))
                    .id();
            Object cuong = editor.addVertex("người", null, Map.of("tên", "Lê Cường", "tuổi", 41))
                    .id();
            Object sao = editor.addVertex("công_ty", null, Map.of("tên", "Sao Mai", "ngành", "phần mềm"))
                    .id();
            Object bien = editor.addVertex("công_ty", null, Map.of("tên", "Biển Xanh", "ngành", "thủy sản"))
                    .id();
            editor.addEdge("làm_ở", an, sao, Map.of("vai_trò", "kỹ sư"));
            editor.addEdge("làm_ở", binh, sao, Map.of("vai_trò", "kế toán trưởng"));
            editor.addEdge("làm_ở", cuong, bien, Map.of("vai_trò", "giám đốc"));
            return editor.addEdge("quen", an, cuong, Map.of());
        });
        return graph;
    }

    /** Mọi đỉnh và cạnh, viết thành chữ để so sánh trước và sau. */
    public String content(Graph graph) {
        return CurrentUser.asSystem(() -> data.read(
                graph,
                view -> List.of(
                                view.vertices(Search.all()).toList(),
                                view.edges(Search.all()).toList())
                        .toString()));
    }
}
