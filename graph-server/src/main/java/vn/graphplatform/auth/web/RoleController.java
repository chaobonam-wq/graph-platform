package vn.graphplatform.auth.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.application.RoleService;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.model.Grant;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Quản trị không gian đặt ra các vai trò. */
@RestController
@RequestMapping(ApiPaths.SPACE + "/auth/roles")
class RoleController {
    /** Một đồ thị có thể có nhiều dòng, nên sắp cả theo nội dung để lần nào xem cũng cùng một thứ tự. */
    private static final Comparator<Grant.Form> ORDER =
            Comparator.comparing(Grant.Form::graph).thenComparing(Grant.Form::toString);

    private final RoleService roles;

    RoleController(RoleService roles) {
        this.roles = roles;
    }

    record RoleForm(String name, String description, List<Grant.Form> grants) {}

    @Allow.SpaceAdmin
    @GetMapping
    Object list(@PathVariable String space) {
        return roles.list(space).stream().map(RoleController::view).toList();
    }

    @Audit("Tạo vai trò")
    @Allow.SpaceAdmin
    @PostMapping
    Object add(@PathVariable String space, @RequestBody RoleForm form) {
        about(form.name());
        return view(roles.save(space, null, form.name(), form.description(), form.grants()));
    }

    @Audit("Sửa vai trò")
    @Allow.SpaceAdmin
    @PutMapping("/{id}")
    Object change(@PathVariable String space, @PathVariable long id, @RequestBody RoleForm form) {
        about(form.name());
        return view(roles.save(space, id, form.name(), form.description(), form.grants()));
    }

    @Audit("Xóa vai trò")
    @Allow.SpaceAdmin
    @DeleteMapping("/{id}")
    void remove(@PathVariable String space, @PathVariable long id) {
        about(roles.find(space, id).name());
        roles.remove(space, id);
    }

    private static Map<String, Object> view(Role role) {
        return Map.of(
                "id",
                role.id(),
                "name",
                role.name(),
                "description",
                role.description(),
                "grants",
                role.grants().stream().map(Grant::form).sorted(ORDER).toList());
    }
}
