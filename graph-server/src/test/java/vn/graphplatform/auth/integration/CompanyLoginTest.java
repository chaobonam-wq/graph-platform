package vn.graphplatform.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.graphplatform.auth.integration.IdentityServer.CLIENT;
import static vn.graphplatform.auth.integration.IdentityServer.person;

import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.IdentityLinker;
import vn.graphplatform.auth.application.OidcSettings;
import vn.graphplatform.auth.domain.ExternalUser;
import vn.graphplatform.auth.domain.LoginRefusedException;
import vn.graphplatform.auth.persistence.IdentityRepository;
import vn.graphplatform.support.People;
import vn.graphplatform.support.PortTest;
import vn.graphplatform.support.Visitor;

@PortTest
class CompanyLoginTest {
    private static final IdentityServer SERVER = new IdentityServer();
    private static final String ME = "/api/v1.3/auth/users/getpersonal";

    @LocalServerPort
    int port;

    @Autowired
    People people;

    @Autowired
    JdbcClient sql;

    @Autowired
    IdentityRepository rows;

    @Autowired
    AccountService accounts;

    @Autowired
    TransactionTemplate transaction;

    private String x;
    private Browser browser;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("graph.oidc.enabled", () -> true);
        registry.add("graph.oidc.issuer", SERVER::issuer);
        registry.add("graph.oidc.client-id", () -> CLIENT);
        registry.add("graph.oidc.client-secret", () -> IdentityServer.SECRET);
        registry.add("graph.oidc.create-accounts", () -> true);
    }

    @AfterAll
    static void stop() {
        SERVER.stop();
    }

    @BeforeEach
    void open() {
        x = UUID.randomUUID().toString().substring(0, 6);
        browser = new Browser(port);
        SERVER.refuses = false;
    }

    private void signIn(Browser browser, String username) throws Exception {
        assertThat(browser.send(
                                "POST",
                                "/api/v1.3/auth/login",
                                "{\"user_name\":\"" + username + "\",\"user_password\":\"mat-khau-thu\"}",
                                false)
                        .statusCode())
                .isEqualTo(200);
    }

    private HttpResponse<String> with(String token, String path) throws Exception {
        return Visitor.withToken(port, token).get(path);
    }

    @Test
    @DisplayName("AUT-16: đăng nhập bằng tài khoản công ty lần đầu thì có tài khoản mới chưa có quyền gì, lần "
            + "sau vẫn là tài khoản đó dù tên bên kia đã đổi")
    void firstTime() throws Exception {
        SERVER.person = person("s-" + x, "lan_" + x, "Lan Anh");
        assertThat(browser.company(false)).isEqualTo("/login?company=ok");
        assertThat(browser.get(ME).body()).contains("lan_" + x, "Lan Anh", "\"is_superadmin\":false");
        assertThat(browser.get("/api/v1.3/graphspaces/DEFAULT/graphs").statusCode())
                .isEqualTo(403);

        SERVER.person = person("s-" + x, "ten_moi_" + x, "Lan Anh");
        Browser other = new Browser(port);
        assertThat(other.company(false)).isEqualTo("/login?company=ok");
        assertThat(other.get(ME).body()).contains("lan_" + x);

        assertThat(sql.sql("select count(*) from audit_log where username = ? and action = 'Đăng nhập "
                                + "bằng tài khoản công ty' and status = 200")
                        .param("lan_" + x)
                        .query(Long.class)
                        .single())
                .isEqualTo(2);
    }

    @Test
    @DisplayName("AUT-16: trùng tên với một tài khoản đã có thì không vào được tài khoản đó")
    void sameNameIsNotSamePerson() throws Exception {
        SERVER.person = person("gia-" + x, "admin", "Không phải admin");
        assertThat(browser.company(false)).isEqualTo("/login?company=name_taken");
        assertThat(browser.get(ME).statusCode()).isEqualTo(401);
        assertThat(rows.findByIssuerAndSubject(SERVER.issuer(), "gia-" + x)).isEmpty();
    }

    @Test
    @DisplayName("AUT-16: tự nối tài khoản đang dùng với tài khoản công ty rồi bỏ nối; mỗi tài khoản công ty "
            + "chỉ nối với một tài khoản")
    void link() throws Exception {
        String username = "cu_" + x;
        people.account(username);
        SERVER.person = person("n-" + x, "bat_ky", "Bất kỳ");
        assertThat(browser.company(true))
                .as("chưa đăng nhập thì không có gì để nối")
                .isEqualTo("/login?company=session_expired");
        signIn(browser, username);
        assertThat(browser.company(true)).isEqualTo("/profile?company=linked");
        assertThat(browser.get(CompanyLogin.ROOT + "/link").body())
                .contains("\"available\":true")
                .doesNotContain("\"linked_at\":null");

        Browser elsewhere = new Browser(port);
        assertThat(elsewhere.company(false)).isEqualTo("/login?company=ok");
        assertThat(elsewhere.get(ME).body()).contains(username);

        people.account("khac_" + x);
        Browser other = new Browser(port);
        signIn(other, "khac_" + x);
        assertThat(other.company(true)).isEqualTo("/profile?company=used");
        SERVER.person = person("n2-" + x, "bat_ky", "Bất kỳ");
        assertThat(browser.company(true)).isEqualTo("/profile?company=already_linked");

        assertThat(browser.send("DELETE", CompanyLogin.ROOT + "/link", null, false)
                        .statusCode())
                .isEqualTo(200);
        assertThat(browser.get(CompanyLogin.ROOT + "/link").body()).contains("\"linked_at\":null");
    }

    @Test
    @DisplayName("AUT-16: người khác đăng nhập trên trình duyệt còn phiên cũ thì vào "
            + "tài khoản của họ, không bị nối vào phiên cũ")
    void loginIsNotLink() throws Exception {
        String before = "truoc_" + x;
        people.account(before);
        signIn(browser, before);
        SERVER.person = person("sau-" + x, "sau_" + x, "Người đến sau");
        assertThat(browser.company(false)).isEqualTo("/login?company=ok");
        assertThat(browser.get(ME).body()).contains("sau_" + x);
        assertThat(rows.findByAccountId(accounts.find(before).id())).isEmpty();
    }

    @Test
    @DisplayName("AUT-16: quay về bằng trình duyệt khác, quay về hai lần hoặc bị từ chối ở bên kia thì không vào được")
    void badReturns() throws Exception {
        SERVER.person = person("x-" + x, "x_" + x, "X");
        String back = browser.leave(false);
        assertThat(Browser.location(new Browser(port).send("GET", back, null, true)))
                .isEqualTo("/login?company=failed");
        assertThat(Browser.location(browser.send("GET", back, null, true))).isEqualTo("/login?company=ok");
        assertThat(Browser.location(browser.send("GET", back, null, true))).isEqualTo("/login?company=failed");
        SERVER.refuses = true;
        assertThat(new Browser(port).company(false)).isEqualTo("/login?company=failed");
    }

    @Test
    @DisplayName("AUT-16: tài khoản bị khóa thì không vào được, phiên đang mở cũng hết hiệu lực ngay")
    void locked() throws Exception {
        String username = "khoa_" + x;
        SERVER.person = person("k-" + x, username, "Khóa");
        assertThat(browser.company(false)).isEqualTo("/login?company=ok");
        accounts.update(username, new AccountService.Form(null, null, null, null, null, true));
        assertThat(browser.get(ME).statusCode()).isEqualTo(401);
        assertThat(browser.company(false)).isEqualTo("/login?company=disabled");
        assertThat(with(SERVER.jwt(CLIENT, 300, "JWT", SERVER.person), "/auth/users/getpersonal")
                        .statusCode())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("AUT-17: chương trình gọi API bằng JWT với đúng quyền của người đó, "
            + "và không đổi được mật khẩu hay tạo API token")
    void jwt() throws Exception {
        Map<String, Object> robot = Map.of("sub", "r-" + x, "preferred_username", "may_" + x);
        for (String type : List.of("JWT", "at+jwt")) {
            HttpResponse<String> answer = with(SERVER.jwt(CLIENT, 300, type, robot), "/auth/users/getpersonal");
            assertThat(answer.statusCode()).as(answer.body()).isEqualTo(200);
            assertThat(answer.body()).contains("may_" + x);
        }
        String token = SERVER.jwt(CLIENT, 300, "JWT", robot);
        assertThat(with(token, "/graphspaces/DEFAULT/graphs").statusCode()).isEqualTo(403);
        people.add("may_" + x, "DEFAULT", "Người xem");
        assertThat(with(token, "/graphspaces/DEFAULT/graphs").statusCode()).isEqualTo(200);
        assertThat(Visitor.withToken(port, token)
                        .post("/auth/tokens", Map.of("name", "thử"))
                        .statusCode())
                .isEqualTo(403);
    }

    @Test
    @DisplayName(
            "AUT-17: JWT cấp cho ứng dụng khác, đã hết hạn, của nơi khác hoặc do người khác ký thì không dùng được")
    void badJwt() throws Exception {
        Map<String, Object> robot = Map.of("sub", "b-" + x, "preferred_username", "xau_" + x);
        var otherKey = new RSAKeyGenerator(2048).keyID("k1").generate();
        for (String bad : List.of(
                SERVER.jwt("ung-dung-khac", 300, "JWT", robot),
                SERVER.jwt(CLIENT, -300, "JWT", robot),
                SERVER.jwt(CLIENT, 300, "logout+jwt", robot),
                SERVER.jwt(CLIENT, 300, "JWT", Map.of("preferred_username", "xau_" + x)),
                IdentityServer.jwt(otherKey, SERVER.issuer(), CLIENT, 300, "JWT", robot),
                "khong.phai.jwt",
                "linh-tinh")) {
            assertThat(with(bad, "/auth/users/getpersonal").statusCode())
                    .as(bad)
                    .isEqualTo(401);
        }
        assertThat(with("gp_sai", "/auth/users/getpersonal").statusCode()).isEqualTo(401);
        assertThat(accounts.exists("xau_" + x)).isFalse();
    }

    private IdentityLinker identities(boolean create, String... domains) {
        return new IdentityLinker(
                rows,
                accounts,
                new OidcSettings(
                        true, SERVER.issuer(), CLIENT, "x", "", "", "preferred_username", create, List.of(domains)),
                transaction);
    }

    @Test
    @DisplayName("AUT-16: chỉ tự mở tài khoản khi được bật, và chỉ cho email đã xác minh thuộc tên miền cho phép")
    void whoMayComeIn() {
        ExternalUser ours = new ExternalUser(SERVER.issuer(), "o-" + x, person("o-" + x, "o_" + x, "Ô"));
        assertThatThrownBy(() -> identities(false).account(ours))
                .isInstanceOf(LoginRefusedException.class)
                .hasMessageContaining("chưa có tài khoản");
        assertThatThrownBy(() -> identities(true, "khac.vn").account(ours)).isInstanceOf(LoginRefusedException.class);
        ExternalUser unproven = new ExternalUser(
                SERVER.issuer(),
                "o-" + x,
                Map.of("email", "o@cong-ty.vn", "email_verified", false, "preferred_username", "o_" + x));
        assertThatThrownBy(() -> identities(true, "cong-ty.vn").account(unproven))
                .isInstanceOf(LoginRefusedException.class);
        assertThat(identities(true, "cong-ty.vn").account(ours).username()).isEqualTo("o_" + x);
        // Đã có tài khoản rồi thì vào được cả khi việc tự mở đã tắt.
        assertThat(identities(false).account(ours).username()).isEqualTo("o_" + x);
        ExternalUser odd = new ExternalUser(
                SERVER.issuer(),
                "tên có dấu",
                Map.of("preferred_username", "Trần Văn A", "email", "a_" + x + "@cong-ty.vn"));
        assertThat(identities(true).account(odd).username()).isEqualTo("a_" + x + "@cong-ty.vn");
    }

    @Test
    @DisplayName("AUT-16: cấu hình thiếu, hoặc cho cả thế giới tự mở tài khoản, thì máy chủ báo ngay khi khởi động")
    void badSettings() {
        assertThatThrownBy(() -> new OidcSettings(true, "", CLIENT, "x", "", "", "sub", false, List.of()))
                .hasMessageContaining("graph.oidc.issuer");
        assertThatThrownBy(() -> new OidcSettings(
                        true, "https://accounts.google.com", CLIENT, "x", "", "", "sub", true, List.of()))
                .hasMessageContaining("graph.oidc.email-domains");
        assertThat(new OidcSettings(
                                true,
                                "https://accounts.google.com",
                                CLIENT,
                                "x",
                                "",
                                "",
                                "sub",
                                true,
                                List.of("cong-ty.vn"))
                        .audience())
                .isEqualTo(CLIENT);
    }
}
