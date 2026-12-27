package vn.graphplatform.catalog.web;

import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.api.GraphDetail;
import vn.graphplatform.catalog.application.GraphService;
import vn.graphplatform.catalog.application.SpaceService;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

@RestController
@RequestMapping(ApiPaths.GRAPHS)
class GraphController {
    private final GraphService graphs;
    private final SpaceService spaces;
    private final PermissionService permissions;
    private final List<GraphDetail> details;

    GraphController(
            GraphService graphs, SpaceService spaces, PermissionService permissions, List<GraphDetail> details) {
        this.graphs = graphs;
        this.spaces = spaces;
        this.permissions = permissions;
        this.details = details;
    }

    record GraphForm(String nickname, String schema) {}

    record CopyForm(String graphspace, String name, String nickname, int loadData) {}

    @Allow.SpaceMember
    @GetMapping
    Object page(
            @PathVariable String space,
            @RequestParam(required = false) String query,
            @RequestParam(name = "create_time", required = false) String created,
            Paging paging) {
        String spaceName = spaces.get(space).nickname();
        List<Graph> found = Names.search(graphs.list(space), query, graph -> graph.name() + " " + graph.nickname());
        if (created != null && !created.isBlank()) {
            found = found.stream()
                    .filter(graph -> graph.createdAt().toString().startsWith(created))
                    .toList();
        }
        return Page.cut(found, paging).map(graph -> view(graph, spaceName));
    }

    @Allow.SpaceMember
    @GetMapping("/list")
    Object names(@PathVariable String space) {
        return Map.of("graphs", graphs.list(space).stream().map(Graph::name).toList());
    }

    @Allow.SpaceMember
    @GetMapping("/default")
    Object defaultGraph(@PathVariable String space) {
        return Map.of(
                "default_graph",
                graphs.list(space).stream()
                        .filter(Graph::isDefault)
                        .map(Graph::name)
                        .toList());
    }

    @Allow.GraphReader
    @GetMapping("/{graph}/get")
    Object get(@PathVariable String space, @PathVariable String graph) {
        return view(graphs.get(space, graph));
    }

    @Audit("Tạo đồ thị")
    @Allow.SpaceAdmin
    @PostMapping("/{graph}")
    Object create(@PathVariable String space, @PathVariable String graph, @RequestBody GraphForm form) {
        return view(graphs.create(space, graph, form.nickname(), form.schema()));
    }

    @Audit("Đổi tên đồ thị")
    @Allow.SpaceAdmin
    @PutMapping("/{graph}")
    Object rename(@PathVariable String space, @PathVariable String graph, @RequestBody GraphForm form) {
        return view(graphs.rename(graphs.get(space, graph), form.nickname()));
    }

    @Audit("Xóa đồ thị")
    @Allow.SpaceAdmin
    @DeleteMapping("/{graph}")
    void delete(@PathVariable String space, @PathVariable String graph) {
        graphs.delete(graphs.get(space, graph));
    }

    @Audit("Xóa trắng đồ thị")
    @Allow.SpaceAdmin
    @PostMapping("/{graph}/clear")
    void clear(@PathVariable String space, @PathVariable String graph) {
        graphs.clear(graphs.get(space, graph));
    }

    @Audit("Nhân bản đồ thị")
    @Allow.SpaceAdmin
    @PostMapping("/{graph}/clone")
    Object copy(@PathVariable String space, @PathVariable String graph, @RequestBody CopyForm form) {
        about(form.nickname() == null ? form.name() : form.nickname());
        String to = form.graphspace() == null ? space : form.graphspace();
        if (!permissions.admin(to)) {
            throw forbidden("Bạn không có quyền tạo đồ thị trong không gian '%s'", to);
        }
        return view(graphs.copy(graphs.get(space, graph), to, form.name(), form.nickname(), form.loadData() != 0));
    }

    @Audit("Đặt đồ thị mặc định")
    @Allow.SpaceAdmin
    @PostMapping("/{graph}/default")
    void makeDefault(@PathVariable String space, @PathVariable String graph) {
        graphs.makeDefault(graphs.get(space, graph));
    }

    /** Có hiện kết quả thuật toán trên đỉnh không. Giao diện quy ước 0 là có, 1 là không. */
    @Allow.GraphReader
    @GetMapping("/{graph}/graph_read_mode")
    Object readMode(@PathVariable String space, @PathVariable String graph) {
        return Map.of("status", graphs.get(space, graph).readOlap() ? "0" : "1");
    }

    @Audit("Bật tắt hiện kết quả thuật toán")
    @Allow.GraphKeeper
    @PutMapping("/{graph}/graph_read_mode")
    void readMode(@PathVariable String space, @PathVariable String graph, @RequestBody int mode) {
        graphs.showResults(graphs.get(space, graph), mode == 0);
    }

    /** Để giao diện biết ẩn những nút người này bấm vào cũng không được. */
    private static Map<String, Boolean> access(Access access) {
        return Map.of(
                "write",
                access.some(Action.WRITE),
                "delete",
                access.some(Action.DELETE),
                "execute",
                access.execute(),
                "keep",
                access.keeps());
    }

    private Map<String, Object> view(Graph graph) {
        return view(graph, spaces.get(graph.space()).nickname());
    }

    private Map<String, Object> view(Graph graph, String spaceName) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("name", graph.name());
        view.put("nickname", graph.nickname());
        view.put("graphspace", graph.space());
        view.put("graphspace_nickname", spaceName);
        view.put("default", graph.isDefault());
        view.put("creator", graph.creator());
        view.put("create_time", graph.createdAt());
        view.put("status", "created");
        view.put("access", access(permissions.on(graph.space(), graph.name())));
        details.forEach(detail -> detail.describe(graph, view));
        return view;
    }
}
