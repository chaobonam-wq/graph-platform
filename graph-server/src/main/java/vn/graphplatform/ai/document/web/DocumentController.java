package vn.graphplatform.ai.document.web;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.web.api.AuditTarget.about;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.ai.document.application.DocumentSearch;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.document.application.DocumentService.Entry;
import vn.graphplatform.ai.document.domain.Document;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Tài liệu của một đồ thị. */
@RestController
@RequestMapping(ApiPaths.GRAPH + "/documents")
class DocumentController {
    private static final int MOST_FOUND = 50;

    private final GraphCatalog graphs;
    private final DocumentService documents;
    private final DocumentSearch search;
    private final DataSize limit;

    DocumentController(
            GraphCatalog graphs,
            DocumentService documents,
            DocumentSearch search,
            @Value("${graph.ai.document-limit:20MB}") DataSize limit) {
        this.graphs = graphs;
        this.documents = documents;
        this.search = search;
        this.limit = limit;
    }

    @Allow.GraphReader
    @GetMapping
    Object page(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(required = false) String query,
            Paging paging) {
        return Page.cut(
                        Names.search(
                                documents.list(graphs.get(space, graph)),
                                query,
                                entry -> entry.document().name()),
                        paging)
                .map(DocumentController::view);
    }

    /** Nhận một file; nội dung yêu cầu chính là file. */
    @Audit("Tải lên tài liệu")
    @Allow.GraphWriter
    @PostMapping(consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    Object add(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String name,
            @RequestParam(defaultValue = "false") boolean replace,
            HttpServletRequest request)
            throws IOException {
        about(name);
        byte[] file = request.getInputStream().readNBytes((int) limit.toBytes() + 1);
        check(file.length <= limit.toBytes(), "Tài liệu lớn quá %d MB", limit.toMegabytes());
        return view(new Entry(documents.add(graphs.get(space, graph), name, file, replace), 0));
    }

    @Audit("Xóa tài liệu")
    @Allow.GraphWriter
    @DeleteMapping("/{id}")
    void delete(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph found = graphs.get(space, graph);
        about(documents.get(found, id).name());
        documents.delete(found, id);
    }

    @Allow.GraphReader
    @GetMapping("/{id}/chunks")
    Object chunks(@PathVariable String space, @PathVariable String graph, @PathVariable long id, Paging paging) {
        return documents
                .page(documents.get(graphs.get(space, graph), id), paging)
                .map(chunk -> Map.of("seq", chunk.seq(), "content", chunk.content()));
    }

    @Allow.GraphReader
    @GetMapping("/search")
    Object search(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam String query,
            @RequestParam(defaultValue = "10") int limit) {
        check(!query.isBlank() && query.length() <= 2_000, "Câu cần tìm dài từ 1 đến 2000 ký tự");
        return search.search(graphs.get(space, graph), query, Math.clamp(limit, 1, MOST_FOUND));
    }

    @Audit("Tính vector cho tài liệu")
    @Allow.GraphWriter
    @PostMapping("/vectors")
    Object embed(@PathVariable String space, @PathVariable String graph) {
        return Map.of("task_id", documents.embed(graphs.get(space, graph)).id());
    }

    private static Map<String, Object> view(Entry entry) {
        Document document = entry.document();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", document.id());
        view.put("name", document.name());
        view.put("size", document.size());
        view.put("chunks", document.chunks());
        view.put("vectors", entry.vectors());
        view.put("problem", document.problem());
        view.put("creator", document.creator());
        view.put("created_at", document.createdAt());
        return view;
    }
}
