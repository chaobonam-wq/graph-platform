package vn.graphplatform.schema.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.schema.application.SchemaTemplateService;
import vn.graphplatform.schema.domain.SchemaTemplate;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Các mẫu cấu trúc của một không gian. */
@RestController
@RequestMapping(ApiPaths.SPACE + "/schematemplates")
class SchemaTemplateController {
    private final SchemaTemplateService templates;

    SchemaTemplateController(SchemaTemplateService templates) {
        this.templates = templates;
    }

    record TemplateForm(String name, String schema) {}

    @Allow.SpaceMember
    @GetMapping
    Object page(@PathVariable String space, @RequestParam(required = false) String query, Paging paging) {
        return Page.cut(Names.search(templates.list(space), query, SchemaTemplate::name), paging);
    }

    @Allow.SpaceMember
    @GetMapping("/{name}")
    SchemaTemplate get(@PathVariable String space, @PathVariable String name) {
        return templates.get(space, name);
    }

    @Audit("Tạo mẫu cấu trúc")
    @Allow.SpaceAdmin
    @PostMapping
    Object create(@PathVariable String space, @RequestBody TemplateForm form) {
        about(form.name());
        return templates.create(space, form.name(), form.schema());
    }

    @Audit("Sửa mẫu cấu trúc")
    @Allow.SpaceAdmin
    @PutMapping("/{name}")
    Object update(@PathVariable String space, @PathVariable String name, @RequestBody TemplateForm form) {
        return templates.update(space, name, form.schema());
    }

    @Audit("Xóa mẫu cấu trúc")
    @Allow.SpaceAdmin
    @DeleteMapping("/{name}")
    void delete(@PathVariable String space, @PathVariable String name) {
        templates.delete(space, name);
    }
}
