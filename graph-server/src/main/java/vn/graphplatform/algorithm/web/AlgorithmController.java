package vn.graphplatform.algorithm.web;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import vn.graphplatform.algorithm.application.AlgorithmService;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
@RequestMapping(ApiPaths.GRAPH + "/algorithms")
class AlgorithmController {
    private final GraphCatalog graphs;
    private final AlgorithmService algorithms;

    AlgorithmController(GraphCatalog graphs, AlgorithmService algorithms) {
        this.graphs = graphs;
        this.algorithms = algorithms;
    }

    /** Thuật toán đi từ vài đỉnh, trả lời ngay. */
    @Audit(value = "Chạy thuật toán", often = true)
    @Allow.GraphRunner
    @PostMapping("/oltp/{algorithm}")
    Object run(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String algorithm,
            @RequestBody Map<String, Object> params) {
        return algorithms.run(graphs.get(space, graph), algorithm, params);
    }

    /** Thuật toán trên toàn đồ thị, chạy ở nền. */
    @Audit("Chạy thuật toán ở nền")
    @Allow.GraphRunner
    @PostMapping("/olap/{algorithm}")
    Object submit(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable String algorithm,
            @RequestBody Map<String, Object> params) {
        return Map.of(
                "task_id",
                algorithms.submit(graphs.get(space, graph), algorithm, params).id());
    }

    @Allow.GraphReader
    @GetMapping("/olap")
    Object runs(@PathVariable String space, @PathVariable String graph, Paging paging) {
        return algorithms.runs(graphs.get(space, graph), paging);
    }

    @Allow.GraphReader
    @GetMapping("/olap/{id}")
    Object run(@PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        return algorithms.run(graphs.get(space, graph), id);
    }

    /** @param label chỉ lấy các đỉnh loại này, để thành phố không chen vào bảng xếp hạng người. Bỏ trống thì lấy hết */
    @Allow.GraphReader
    @GetMapping("/olap/{id}/rows")
    Object rows(
            @PathVariable String space,
            @PathVariable String graph,
            @PathVariable long id,
            @RequestParam(required = false) String label,
            Paging paging) {
        return algorithms.rows(graphs.get(space, graph), id, label, paging);
    }

    @Allow.GraphReader
    @GetMapping("/olap/{id}/csv")
    ResponseEntity<StreamingResponseBody> csv(
            @PathVariable String space, @PathVariable String graph, @PathVariable long id) {
        Graph found = graphs.get(space, graph);
        String name = found.name() + "-" + algorithms.run(found, id).get("algorithm") + "-" + id + ".csv";
        StreamingResponseBody body = out -> writeResult(found, id, out);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(name, StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(body);
    }

    private void writeResult(Graph graph, long id, OutputStream out) throws IOException {
        Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        // Excel cần dấu này để hiểu file là UTF-8.
        writer.write('\uFEFF');
        algorithms.export(graph, id, cells -> write(writer, cells));
        writer.flush();
    }

    /** Ô bắt đầu bằng những dấu này bị Excel coi là công thức và chạy luôn, nên thêm dấu nháy để nó chỉ là chữ. */
    static String cell(String text) {
        boolean formula = !text.isEmpty()
                && "=+-@\t\r".indexOf(text.charAt(0)) >= 0
                && !text.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?");
        return '"' + (formula ? "'" : "") + text.replace("\"", "\"\"") + '"';
    }

    private static void write(Writer writer, List<String> cells) {
        try {
            writer.write(cells.stream().map(AlgorithmController::cell).collect(Collectors.joining(",", "", "\r\n")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
