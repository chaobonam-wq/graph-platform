package vn.graphplatform.ai.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.web.api.ApiPaths;

/** Người này dùng được phần AI nào trên đồ thị này, để giao diện không bày ra nút bấm vào là lỗi. */
@RestController
class AiStatusController {
    private final GraphCatalog graphs;
    private final PermissionService permissions;
    private final AiGateway aiGateway;
    private final DocumentService documents;

    AiStatusController(
            GraphCatalog graphs, PermissionService permissions, AiGateway aiGateway, DocumentService documents) {
        this.graphs = graphs;
        this.permissions = permissions;
        this.aiGateway = aiGateway;
        this.documents = documents;
    }

    @Allow.GraphReader
    @GetMapping(ApiPaths.GRAPH + "/ai-status")
    Object status(@PathVariable String space, @PathVariable String graph) {
        Graph target = graphs.get(space, graph);
        Access access = permissions.on(space, graph);
        return Map.of(
                "chat",
                ready(access.execute(), "chạy truy vấn trên đồ thị này", ModelPurpose.CHAT),
                "extract",
                ready(access.some(Action.WRITE), "ghi vào đồ thị này", ModelPurpose.EXTRACT),
                "schema",
                ready(access.keeps(), "sửa cấu trúc của đồ thị này", ModelPurpose.EXTRACT),
                "embedding",
                ready(true, "", ModelPurpose.EMBEDDING),
                "documents",
                Map.of("readable", documents.readable(target), "writable", documents.writable(target)),
                "proposals",
                Map.of("all", access.whole(Action.READ), "writable", access.some(Action.WRITE)));
    }

    /** Thiếu quyền thì nói thiếu quyền trước, vì người đó có đợi quản trị viên bật mô hình cũng không dùng được. */
    private Map<String, Object> ready(boolean allowed, String right, ModelPurpose modelPurpose) {
        Optional<String> obstacle =
                allowed ? aiGateway.obstacle(modelPurpose, Sends.DATA) : Optional.of("Bạn chưa có quyền " + right);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("available", obstacle.isEmpty());
        view.put("model", aiGateway.name(modelPurpose).orElse(null));
        view.put("reason", obstacle.orElse(null));
        return view;
    }
}
