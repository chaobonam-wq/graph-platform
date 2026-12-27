package vn.graphplatform.operations.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.cluster.api.Cluster;
import vn.graphplatform.web.api.ApiPaths;

/** Giao diện hỏi địa chỉ này trước khi đăng nhập, để biết cần hiện những màn hình nào. */
@RestController
class ConfigController {
    private static final List<String> READY = List.of(
            "pd_enabled",
            "server_capabilities_verified",
            "auth_enabled",
            "graph_create_enabled",
            "schema_clone_enabled",
            "gremlin_enabled",
            "cypher_enabled",
            "algorithms_enabled",
            "data_import_enabled",
            "text2gql_enabled");

    private final boolean companyLogin;
    private final boolean kafka;
    private final Cluster cluster;

    ConfigController(
            @Value("${graph.oidc.enabled:false}") boolean companyLogin,
            @Value("${spring.kafka.bootstrap-servers:}") String kafkaServers,
            Cluster cluster) {
        this.companyLogin = companyLogin;
        this.kafka = !kafkaServers.isBlank();
        this.cluster = cluster;
    }

    @Allow.Anyone
    @GetMapping(ApiPaths.ROOT + "/config")
    Object config() {
        Map<String, Object> view = new LinkedHashMap<>();
        READY.forEach(name -> view.put(name, true));
        view.put("company_login_enabled", companyLogin);
        view.put("cluster_enabled", cluster.enabled());
        view.put("kafka_enabled", kafka);
        return view;
    }
}
