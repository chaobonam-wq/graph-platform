package vn.graphplatform.ingest.datasource.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.ingest.datasource.application.DatasourceService;
import vn.graphplatform.ingest.datasource.application.DatasourceService.Form;
import vn.graphplatform.ingest.datasource.application.DatasourceService.Preview;
import vn.graphplatform.ingest.datasource.application.UploadService;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.web.SourceRowView;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Nguồn dữ liệu của một không gian. Mật khẩu chỉ nhận vào, không bao giờ trả ra. */
@RestController
@RequestMapping(ApiPaths.SPACE + "/datasources")
public class DatasourceController {
    private final DatasourceService datasources;
    private final UploadService uploads;

    DatasourceController(DatasourceService datasources, UploadService uploads) {
        this.datasources = datasources;
        this.uploads = uploads;
    }

    @Allow.SpaceWriter
    @GetMapping
    Object page(@PathVariable String space, @RequestParam(required = false) String query, Paging paging) {
        Map<Long, Long> uses = datasources.uses(space);
        return Page.cut(Names.search(datasources.list(space), query, Datasource::name), paging)
                .map(source -> view(source, uses.getOrDefault(source.id(), 0L)));
    }

    @Audit("Tạo nguồn dữ liệu")
    @Allow.SpaceWriter
    @PostMapping
    Object create(@PathVariable String space, @RequestBody Form form) {
        about(form.name());
        return view(datasources.create(space, form));
    }

    @Audit("Sửa nguồn dữ liệu")
    @Allow.SpaceWriter
    @PutMapping("/{id}")
    Object update(@PathVariable String space, @PathVariable long id, @RequestBody Form form) {
        about(form.name());
        return view(datasources.update(space, id, form));
    }

    @Audit("Xóa nguồn dữ liệu")
    @Allow.SpaceWriter
    @DeleteMapping("/{id}")
    void delete(@PathVariable String space, @PathVariable long id) {
        about(datasources.get(space, id).name());
        datasources.delete(space, id);
    }

    @Allow.SpaceWriter
    @GetMapping("/{id}/preview")
    Object preview(@PathVariable String space, @PathVariable long id) {
        return view(datasources.preview(datasources.get(space, id)));
    }

    /**
     * Thử một cấu hình chưa lưu. {@code id} là nguồn đang sửa, để không phải nhập lại mật khẩu. {@code rows} là số dòng
     * muốn xem.
     */
    @Audit("Thử nối tới nguồn dữ liệu")
    @Allow.SpaceWriter
    @PostMapping("/preview")
    Object preview(
            @PathVariable String space,
            @RequestParam(required = false) Long id,
            @RequestParam(defaultValue = "20") int rows,
            @RequestBody Form form) {
        about(form.name());
        return view(datasources.preview(space, id == null ? null : datasources.get(space, id), form, rows));
    }

    @Audit("")
    @Allow.SpaceWriter
    @PostMapping("/tables")
    Object tables(@PathVariable String space, @RequestParam(required = false) Long id, @RequestBody Form form) {
        return datasources.tables(space, id == null ? null : datasources.get(space, id), form);
    }

    /** Nhận một file; nội dung yêu cầu chính là file. Trả về định dạng đoán được cùng vài dòng đầu. */
    @Audit("Tải lên file dữ liệu")
    @Allow.SpaceWriter
    @PostMapping(path = "/files", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    Object upload(@PathVariable String space, @RequestParam String name, HttpServletRequest request)
            throws IOException {
        about(name);
        return uploads.receive(name, request.getInputStream());
    }

    /** Như trên, nhưng file Excel thì lấy mọi trang tính, mỗi trang tính là một bảng riêng mang tên trang. */
    @Audit("Tải lên bộ file dữ liệu")
    @Allow.SpaceWriter
    @PostMapping(path = "/files/tables", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    Object uploadTables(@PathVariable String space, @RequestParam String name, HttpServletRequest request)
            throws IOException {
        about(name);
        return uploads.receiveTables(name, request.getInputStream());
    }

    private Map<String, Object> view(Datasource source) {
        return view(source, datasources.uses(source));
    }

    private Map<String, Object> view(Datasource source, long uses) {
        Map<String, Object> view = new LinkedHashMap<>();
        boolean editable = datasources.mayEdit(source);
        view.put("id", source.id());
        view.put("name", source.name());
        view.put("type", source.type());
        // Địa chỉ và tên đăng nhập chỉ cho người sửa được nguồn này thấy.
        view.put("config", editable ? datasources.read(source.config(), JsonNode.class) : null);
        view.put("has_password", source.secret() != null);
        view.put("editable", editable);
        view.put("used_by", uses);
        view.put("creator", source.creator());
        view.put("created_at", source.createdAt());
        view.put("updated_at", source.updatedAt());
        return view;
    }

    private static Map<String, Object> view(Preview preview) {
        return Map.of(
                "columns",
                preview.columns(),
                "rows",
                preview.rows().stream().map(SourceRowView::of).toList());
    }
}
