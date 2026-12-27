package vn.graphplatform.ingest.sample.application;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.api.SchemaCatalog;

/** Nạp dữ liệu mẫu. Mỗi bộ gồm một file câu lệnh schema và một file đỉnh, cạnh trong {@code resources/samples}. */
@Service
public class SampleService {
    private static final List<String> NAMES = List.of("kieu", "phan_mem", "phim");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** @param from tên của đỉnh nguồn trong cùng file */
    record Link(String from, String to, Map<String, Object> properties) {
        Link {
            properties = properties == null ? Map.of() : properties;
        }
    }

    /**
     * @param vertices theo từng loại, danh sách thuộc tính của các đỉnh
     * @param edges theo từng loại, danh sách các cạnh
     */
    record Sample(Map<String, List<Map<String, Object>>> vertices, Map<String, List<Link>> edges) {}

    record Loaded(int vertices, int edges) {}

    private final SchemaCatalog schemas;
    private final GraphDataService graphs;

    SampleService(SchemaCatalog schemas, GraphDataService graphs) {
        this.schemas = schemas;
        this.graphs = graphs;
    }

    /** Chỉ thêm thứ còn thiếu, nên nạp lại lần nữa cũng không sửa hay xóa gì. */
    public Loaded load(Graph graph, String name) {
        if (!NAMES.contains(name)) {
            throw missing("Không có bộ dữ liệu mẫu '%s'", name);
        }
        Sample sample = JSON.readValue(read(name + ".json"), Sample.class);
        schemas.run(graph, read(name + ".groovy"));
        return graphs.write(graph, editor -> {
            Map<Object, Object> ids = new HashMap<>();
            for (Map.Entry<String, List<Map<String, Object>>> vertices :
                    sample.vertices().entrySet()) {
                for (Map<String, Object> properties : vertices.getValue()) {
                    Vertex vertex = editor.addVertex(vertices.getKey(), null, properties, IfExists.KEEP);
                    ids.put(properties.get("tên"), vertex.id());
                }
            }
            int count = 0;
            for (Map.Entry<String, List<Link>> edges : sample.edges().entrySet()) {
                for (Link link : edges.getValue()) {
                    Object source = ids.get(link.from());
                    Object target = ids.get(link.to());
                    editor.addEdge(edges.getKey(), source, target, link.properties(), IfExists.KEEP);
                    count++;
                }
            }
            return new Loaded(ids.size(), count);
        });
    }

    private static String read(String file) {
        try (InputStream in = new ClassPathResource("samples/" + file).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
