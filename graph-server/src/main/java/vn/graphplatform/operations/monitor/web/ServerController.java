package vn.graphplatform.operations.monitor.web;

import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.cluster.api.Cluster;
import vn.graphplatform.cluster.model.ClusterMember;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Các máy chủ trong cụm. Chạy một máy thì danh sách trống, và giao diện không hiện màn hình này. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/operations/servers")
class ServerController {
    /** @param address viết như {@code d=10.0.0.4:8080:9080} */
    record NewServer(String address) {}

    private final Cluster cluster;

    ServerController(Cluster cluster) {
        this.cluster = cluster;
    }

    @Allow.SuperAdmin
    @GetMapping
    Object list() {
        return Map.of("enabled", cluster.enabled(), "servers", cluster.servers());
    }

    @Audit("Thêm máy chủ vào cụm")
    @Allow.SuperAdmin
    @PostMapping
    void add(@RequestBody NewServer server) {
        cluster.add(ClusterMember.parse(server.address == null ? "" : server.address));
    }

    @Audit("Đổi máy chính")
    @Allow.SuperAdmin
    @PostMapping("/{id}/lead")
    void handOver(@PathVariable String id) {
        cluster.handOver(id);
    }

    @Audit("Bỏ máy chủ khỏi cụm")
    @Allow.SuperAdmin
    @DeleteMapping("/{id}")
    void remove(@PathVariable String id) {
        cluster.remove(id);
    }
}
