package vn.graphplatform.graphdata.web;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.graphdata.application.GraphFileImport;
import vn.graphplatform.graphdata.application.GraphFileImport.GraphFile;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Nhập lại file JSON đã xuất ra từ khung vẽ. */
@RestController
@RequestMapping(ApiPaths.GRAPH)
class GraphFileController {
    private final GraphCatalog graphs;
    private final GraphFileImport files;
    private final JsonMapper json;

    GraphFileController(GraphCatalog graphs, GraphFileImport files, JsonMapper json) {
        this.graphs = graphs;
        this.files = files;
        this.json = json;
    }

    @Audit("Nhập đỉnh và cạnh từ file")
    @Allow.GraphReader
    @PostMapping("/import")
    Object add(@PathVariable String space, @PathVariable String graph, @RequestPart MultipartFile file)
            throws IOException {
        GraphFile content;
        try (InputStream body = file.getInputStream()) {
            content = json.readValue(body, GraphFile.class);
        } catch (JacksonException e) {
            throw bad("File không đúng dạng. Hãy chọn file JSON đã xuất ra từ khung vẽ");
        }
        if (content == null) {
            throw bad("File không có gì");
        }
        return files.write(graphs.get(space, graph), content);
    }
}
