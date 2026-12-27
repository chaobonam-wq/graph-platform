package vn.graphplatform.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import vn.graphplatform.support.People;
import vn.graphplatform.support.PortTest;
import vn.graphplatform.support.Visitor;

/** Máy chủ danh tính đang tắt: cổng 1 không có ai nghe. */
@PortTest
@TestPropertySource(
        properties = {
            "graph.oidc.enabled=true",
            "graph.oidc.issuer=http://127.0.0.1:1",
            "graph.oidc.client-id=x",
            "graph.oidc.client-secret=x"
        })
class UnreachableTest {
    @LocalServerPort
    int port;

    @Autowired
    People people;

    @Test
    @DisplayName("AUT-16, AUT-17: máy chủ danh tính đang tắt thì vẫn khởi động được, vẫn "
            + "đăng nhập được bằng mật khẩu và API token")
    void stillWorks() throws Exception {
        assertThat(Browser.location(new Browser(port).get(CompanyLogin.ROOT + "/start/company")))
                .isEqualTo("/login?company=failed");
        String jwt = new IdentityServer().jwt("x", 300, "JWT", Map.of("sub", "a"));
        assertThat(Visitor.withToken(port, jwt).get("/auth/users/getpersonal").statusCode())
                .isEqualTo(502);

        people.account("van_vao_duoc");
        Visitor person = Visitor.signIn(port, "van_vao_duoc");
        assertThat(person.get("/auth/users/getpersonal").statusCode()).isEqualTo(200);
        assertThat(Visitor.withToken(port, person.newToken().path("secret").asString())
                        .get("/auth/users/getpersonal")
                        .statusCode())
                .isEqualTo(200);
    }
}
