package vn.graphplatform.ingest.export.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.ingest.export.application.ExportService;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.web.CsvDownload;
import vn.graphplatform.web.api.ApiPaths;

/** Xuất dữ liệu của đồ thị ra CSV. */
@RestController
class ExportController {
    private final ExportService exports;

    ExportController(ExportService exports) {
        this.exports = exports;
    }

    /** Mọi đỉnh hoặc cạnh của một loại, chỉ gồm những gì người gọi được xem. File này nhập lại được. */
    @Allow.GraphReader
    @GetMapping(ApiPaths.GRAPH + "/export")
    ResponseEntity<StreamingResponseBody> export(
            @PathVariable String space,
            @PathVariable String graph,
            @RequestParam(defaultValue = "false") boolean edges,
            @RequestParam String label) {
        // Mở nguồn ngay ở đây, để thiếu quyền hay sai tên thì còn kịp báo lỗi thay vì trả về một file cụt.
        RowReader reader = exports.open(space, graph, edges, label);
        String user = CurrentUser.name();
        String fileName = graph + " - " + label + ".csv";
        return CsvDownload.of(fileName, out -> CurrentUser.as(user, () -> exports.write(reader, out)));
    }
}
