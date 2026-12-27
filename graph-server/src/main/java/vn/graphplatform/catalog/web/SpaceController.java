package vn.graphplatform.catalog.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.application.SpaceService;
import vn.graphplatform.catalog.domain.Space;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
@RequestMapping(ApiPaths.SPACES)
class SpaceController {
    private final SpaceService spaces;
    private final PermissionService permissions;

    SpaceController(SpaceService spaces, PermissionService permissions) {
        this.spaces = spaces;
        this.permissions = permissions;
    }

    record SpaceForm(String name, String nickname, String description, Integer maxGraphNumber) {}

    @Allow.User
    @GetMapping
    Object page(@RequestParam(required = false) String query, Paging paging) {
        List<Space> found = Names.search(spaces.mine(), query, space -> space.name() + " " + space.nickname());
        return Page.cut(found, paging).map(this::view);
    }

    @Allow.User
    @GetMapping("/list")
    Object names() {
        List<Space> mine = spaces.mine();
        return Map.of(
                "graphspaces",
                mine.stream().map(Space::name).toList(),
                "nicknames",
                mine.stream().collect(Collectors.toMap(Space::name, Space::nickname)));
    }

    @Allow.SpaceMember
    @GetMapping("/{space}")
    Object get(@PathVariable String space) {
        return view(spaces.get(space));
    }

    @Audit("Tạo không gian")
    @Allow.SuperAdmin
    @PostMapping
    Object create(@RequestBody SpaceForm form) {
        about(form.name());
        return view(spaces.create(form.name(), form.nickname(), form.description(), form.maxGraphNumber()));
    }

    @Audit("Sửa không gian")
    @Allow.SpaceAdmin
    @PutMapping("/{space}")
    Object update(@PathVariable String space, @RequestBody SpaceForm form) {
        return view(spaces.update(space, form.nickname(), form.description(), form.maxGraphNumber()));
    }

    @Audit("Xóa không gian")
    @Allow.SuperAdmin
    @DeleteMapping("/{space}")
    void delete(@PathVariable String space) {
        spaces.delete(space);
    }

    private Map<String, Object> view(Space space) {
        return Map.of(
                "name",
                space.name(),
                "nickname",
                space.nickname(),
                "description",
                space.description(),
                "max_graph_number",
                space.maxGraphs(),
                "default",
                Space.DEFAULT.equals(space.name()),
                "auth",
                true,
                "create_time",
                space.createdAt(),
                "admin",
                permissions.admin(space.name()));
    }
}
