package vn.graphplatform.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;
import vn.graphplatform.support.Trouble;

/** Tài khoản, phiên đăng nhập, API token và địa chỉ mạng, đi từ ngoài vào. */
@AppTest
class AccountApiTest {
    private static final String API = "/api/v1.3";
    private static final String PASSWORD = "mat-khau-thu";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    JdbcClient sql;

    @Autowired
    Trouble trouble;

    private ResultActions login(String username, String password) throws Exception {
        return web.perform(post(API + "/auth/login")
                .contentType("application/json")
                .content("{\"user_name\": \"" + username + "\", \"user_password\": \"" + password + "\"}"));
    }

    private MockHttpSession session(String username) throws Exception {
        return (MockHttpSession) login(username, PASSWORD)
                .andExpect(status().isOk())
                .andReturn()
                .getRequest()
                .getSession(false);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, MockHttpSession session)
            throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.session(session));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    @Test
    @DisplayName("AUT-6: sai mật khẩu 5 lần liền thì khóa tên đó, đúng mật khẩu cũng chưa "
            + "vào được; tên không có thật cũng bị như vậy")
    void lockedOut() throws Exception {
        people.account("hay.quen");
        for (String name : new String[] {"hay.quen", "không-có-thật"}) {
            for (int i = 0; i < 5; i++) {
                login(name, "sai").andExpect(status().isUnauthorized());
            }
            login(name, PASSWORD)
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.message").value(containsString("tạm khóa")));
        }
        people.account("nho.ra");
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                login("nho.ra", "sai").andExpect(status().isUnauthorized());
            }
            login("nho.ra", PASSWORD).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Quản trị tạo, sửa, khóa, đặt lại mật khẩu và xóa tài khoản; người thường không làm được")
    void manageAccounts() throws Exception {
        MockHttpSession admin = session("admin");
        String users = API + "/auth/users";
        send(post(users), "{\"username\": \"lan\", \"password\": \"" + PASSWORD + "\", \"nickname\": \"Lan\"}", admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.super_admin").value(false))
                .andExpect(jsonPath("$.data.password").doesNotExist());
        for (String wrong : new String[] {
            "{}",
            "{\"username\": \"lan2\"}",
            "{\"username\": \"lan2\", \"password\": \"ngắn\"}",
            "{\"username\": \"có dấu\", \"password\": \"" + PASSWORD + "\"}",
            "{\"username\": \"System\", \"password\": \"" + PASSWORD + "\"}",
            "{\"username\": \"trung-ten\", \"password\": \"Trung-Ten\"}"
        }) {
            send(post(users), wrong, admin).andExpect(status().isBadRequest());
        }
        send(post(users), "{\"username\": \"LAN\", \"password\": \"" + PASSWORD + "\"}", admin)
                .andExpect(status().isConflict());
        send(get(users).param("query", "lan"), null, admin)
                .andExpect(jsonPath("$.data.records[*].username").value(hasItem("lan")));

        MockHttpSession lan = session("lan");
        send(get(API + "/auth/context"), null, lan)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.capabilities").value(not(hasItem("accounts_manage"))));
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
            get(users),
            post(users).content("{}"),
            put(users + "/admin").content("{}"),
            delete(users + "/admin"),
            get(API + "/auth/addresses"),
            post(API + "/graphspaces").content("{\"name\": \"cua_lan\"}")
        }) {
            send(request.contentType("application/json"), null, lan).andExpect(status().isForbidden());
        }

        send(put(users + "/lan"), "{\"disabled\": true}", admin).andExpect(status().isOk());
        send(get(API + "/auth/context"), null, lan).andExpect(status().isUnauthorized());
        login("lan", PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("bị khóa")));
        send(put(users + "/lan"), "{\"disabled\": false, \"password\": \"mat-khau-moi\"}", admin)
                .andExpect(status().isOk());
        login("lan", PASSWORD).andExpect(status().isUnauthorized());
        login("lan", "mat-khau-moi").andExpect(status().isOk());
        send(delete(users + "/lan"), null, admin).andExpect(status().isOk());
        login("lan", "mat-khau-moi").andExpect(status().isUnauthorized());
        send(delete(users + "/lan"), null, admin).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Tạo nhiều tài khoản một lần: một dòng sai thì không tài khoản nào được tạo, và báo đúng dòng sai")
    void manyAccounts() throws Exception {
        MockHttpSession admin = session("admin");
        String good = "{\"username\": \"%s\", \"password\": \"" + PASSWORD + "\"}";
        send(
                        post(API + "/auth/users/batch"),
                        "[" + good.formatted("nhom1") + "," + good.formatted("nhom2") + "," + good.formatted("NHOM1")
                                + "]",
                        admin)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Dòng 3")));
        assertThat(sql.sql("select count(*) from account where username like 'nhom%'")
                        .query(Long.class)
                        .single())
                .isZero();
        send(
                        post(API + "/auth/users/batch"),
                        "[" + good.formatted("nhom1") + "," + good.formatted("nhom2") + "]",
                        admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(2));
        login("nhom2", PASSWORD).andExpect(status().isOk());
        send(post(API + "/auth/users/batch"), "[]", admin).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("AUT-11: không xóa, khóa hay hạ cấp được quản trị hệ thống cuối cùng")
    void lastSuperAdmin() throws Exception {
        MockHttpSession admin = session("admin");
        String mine = API + "/auth/users/admin";
        for (String change : new String[] {"{\"super_admin\": false}", "{\"disabled\": true}"}) {
            send(put(mine), change, admin)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(containsString("cuối cùng")));
        }
        send(delete(mine), null, admin).andExpect(status().isBadRequest());
        people.account("pho");
        send(put(API + "/auth/users/pho"), "{\"super_admin\": true, \"disabled\": true}", admin)
                .andExpect(status().isOk());
        // Người thứ hai đang bị khóa thì không tính.
        send(delete(mine), null, admin).andExpect(status().isBadRequest());
        send(put(API + "/auth/users/pho"), "{\"disabled\": false}", admin).andExpect(status().isOk());
        send(put(mine), "{\"super_admin\": false}", admin).andExpect(status().isOk());
        MockHttpSession second = session("pho");
        send(put(mine), "{\"super_admin\": true}", second).andExpect(status().isOk());
        send(delete(API + "/auth/users/pho"), null, admin).andExpect(status().isOk());
    }

    @Test
    @DisplayName("AUT-12: Đổi mật khẩu của mình: phiên này dùng tiếp được, phiên ở máy khác thì hết hiệu lực")
    void changePassword() throws Exception {
        people.account("minh");
        MockHttpSession here = session("minh");
        MockHttpSession elsewhere = session("minh");
        send(post(API + "/auth/users/updatepwd"), "{\"oldpwd\": \"sai\", \"newpwd\": \"mat-khau-moi\"}", here)
                .andExpect(status().isBadRequest());
        send(
                        post(API + "/auth/users/updatepwd"),
                        "{\"oldpwd\": \"" + PASSWORD + "\", \"newpwd\": \"mat-khau-moi\"}",
                        here)
                .andExpect(status().isOk());
        send(get(API + "/auth/context"), null, here).andExpect(status().isOk());
        send(get(API + "/auth/context"), null, elsewhere).andExpect(status().isUnauthorized());
        login("minh", PASSWORD).andExpect(status().isUnauthorized());
        send(put(API + "/auth/users/personal"), "{\"nickname\": \"Minh\", \"description\": \"Phòng dữ liệu\"}", here)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user_nickname").value("Minh"));
    }

    @Test
    @DisplayName("CHU-14, AUT-12: hai người cùng lúc sửa một tài khoản thì không ai ghi đè mất phần của người "
            + "kia: đang bị khóa vẫn khóa, mật khẩu mới vẫn là mới")
    void changesAtTheSameTime() throws Exception {
        people.account("cung.luc");
        for (MockHttpServletRequestBuilder own : List.of(
                post(API + "/auth/users/updatepwd")
                        .content("{\"oldpwd\": \"" + PASSWORD + "\", \"newpwd\": \"mat-khau-moi\"}"),
                put(API + "/auth/users/personal").content("{\"nickname\": \"Lúc\", \"description\": \"\"}"))) {
            account("disabled = false, password = '{noop}" + PASSWORD + "'");
            MockHttpSession here = session("cung.luc");
            trouble.meanwhile(
                            () -> account("disabled = true"),
                            () -> send(own.contentType("application/json"), null, here))
                    .andExpect(status().isOk());
            assertThat(sql.sql("select disabled from account where username = 'cung.luc'")
                            .query(Boolean.class)
                            .single())
                    .isTrue();
        }
        MockHttpSession admin = session("admin");
        trouble.meanwhile(
                        () -> account("disabled = false, password = '{noop}mat-khau-khac'"),
                        () -> send(put(API + "/auth/users/cung.luc"), "{\"nickname\": \"Cùng Lúc\"}", admin))
                .andExpect(status().isOk());
        login("cung.luc", "mat-khau-khac").andExpect(status().isOk());
    }

    private void account(String change) {
        sql.sql("update account set " + change + " where username = 'cung.luc'").update();
    }

    @Test
    @DisplayName("AUT-13: API token: gọi thay chủ với đúng quyền của chủ, không tự tạo token hay đổi mật khẩu "
            + "được, xóa hoặc hết hạn là thôi")
    void tokens() throws Exception {
        people.account("may");
        MockHttpSession session = session("may");
        String tokens = API + "/auth/tokens";
        ResultActions made = send(post(tokens), "{\"name\": \"đồng bộ\", \"days\": 30}", session)
                .andExpect(status().isOk());
        String secret = read(made, "$.data.secret");
        int id = read(made, "$.data.id");
        send(get(tokens), null, session)
                .andExpect(jsonPath("$.data[0].name").value("đồng bộ"))
                .andExpect(jsonPath("$.data[0].secret").doesNotExist());
        assertThat(sql.sql("select hash from api_token where id = ?")
                        .param(id)
                        .query(String.class)
                        .single())
                .doesNotContain(secret);

        web.perform(get(API + "/auth/context").header("Authorization", "Bearer " + secret))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user_name").value("may"));
        web.perform(get(API + "/auth/users").header("Authorization", "Bearer " + secret))
                .andExpect(status().isForbidden());
        web.perform(post(tokens)
                        .header("Authorization", "Bearer " + secret)
                        .contentType("application/json")
                        .content("{\"name\": \"x\"}"))
                .andExpect(status().isForbidden());
        web.perform(get(API + "/auth/context").header("Authorization", "Bearer gp_sai"))
                .andExpect(status().isUnauthorized());
        for (String wrong : new String[] {"{\"name\": \" \"}", "{\"name\": \"x\", \"days\": 0}"}) {
            send(post(tokens), wrong, session).andExpect(status().isBadRequest());
        }

        sql.sql("update api_token set expires_at = timestamp '2020-01-01 00:00:00' where id = ?")
                .param(id)
                .update();
        web.perform(get(API + "/auth/context").header("Authorization", "Bearer " + secret))
                .andExpect(status().isUnauthorized());
        sql.sql("update api_token set expires_at = null where id = ?").param(id).update();
        web.perform(get(API + "/auth/context").header("Authorization", "Bearer " + secret))
                .andExpect(status().isOk());
        send(delete(tokens + "/" + id), null, session("admin")).andExpect(status().isNotFound());
        send(delete(tokens + "/" + id), null, session).andExpect(status().isOk());
        web.perform(get(API + "/auth/context").header("Authorization", "Bearer " + secret))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("AUT-14: Địa chỉ mạng được phép: có danh sách thì mạng lạ bị chặn ở mọi "
            + "địa chỉ, và không tự khóa mình ra ngoài được")
    void addresses() throws Exception {
        MockHttpSession admin = session("admin");
        String addresses = API + "/auth/addresses";
        RequestPostProcessor far = from("203.0.113.9");
        RequestPostProcessor near = from("10.1.2.3");
        for (String wrong : new String[] {"nhà.vn", "", "10.1.0.0/99"}) {
            send(post(addresses), "{\"address\": \"" + wrong + "\"}", admin).andExpect(status().isBadRequest());
        }
        send(post(addresses).with(far), "{\"address\": \"10.1.0.0/16\"}", admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("chính bạn")));
        int id = read(
                send(post(addresses), "{\"address\": \"10.1.0.0/16\", \"note\": \"Văn phòng\"}", admin)
                        .andExpect(status().isOk()),
                "$.data.id");
        try {
            web.perform(get(API + "/config").with(far)).andExpect(status().isForbidden());
            web.perform(get("/index.html").with(far)).andExpect(status().isForbidden());
            web.perform(get(API + "/config").with(near)).andExpect(status().isOk());
            web.perform(get(API + "/config")).andExpect(status().isOk());
            send(get(addresses), null, admin)
                    .andExpect(jsonPath("$.data.current").value("127.0.0.1"))
                    .andExpect(jsonPath("$.data.addresses[0].note").value("Văn phòng"));
        } finally {
            send(delete(addresses + "/" + id), null, admin).andExpect(status().isOk());
        }
        web.perform(get(API + "/config").with(far)).andExpect(status().isOk());
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
