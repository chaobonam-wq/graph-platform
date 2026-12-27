package vn.graphplatform.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.support.AppTest;

/** Đi từ ngoài vào, đúng những gì giao diện gửi. */
@AppTest
class ApiTest {
    private static final String API = "/api/v1.3";

    @Autowired
    MockMvc web;

    private MockHttpSession session;

    @BeforeEach
    void login() throws Exception {
        HttpSession created = web.perform(post(API + "/auth/login")
                        .contentType("application/json")
                        .content("{\"user_name\": \"admin\", \"user_password\": \"mat-khau-thu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.is_superadmin").value(true))
                .andReturn()
                .getRequest()
                .getSession(false);
        session = (MockHttpSession) created;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.session(session));
    }

    private ResultActions ok(MockHttpServletRequestBuilder request, String body) throws Exception {
        return send(request, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));
    }

    /** Trình duyệt mã hóa địa chỉ kiểu này, nên không dùng cách tự điền của Spring. */
    private static URI uri(String path, String name, String value) {
        return URI.create(path + "?" + name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName(
            "Giao diện: trang chủ và địa chỉ của màn hình nào cũng trả về trang chính, chưa đăng nhập cũng mở được")
    void pages() throws Exception {
        web.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        for (String path : new String[] {"/index.html", "/login", "/graphspace/DEFAULT/graph/g/meta"}) {
            web.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<title>")));
        }
        web.perform(get("/assets/không-có.js")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName(
            "Giao diện: file mang mã băm trong tên thì trình duyệt giữ lại mãi, trang chính thì lần nào cũng hỏi lại")
    void caching() throws Exception {
        web.perform(get("/assets/mau-1a2b.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"));
        web.perform(get("/index.html")).andExpect(header().string("Cache-Control", "no-cache"));
    }

    @Test
    @DisplayName("AUT-2, AUT-5: chưa đăng nhập thì mọi API đều trả 401, trừ những địa chỉ công khai")
    void anonymous() throws Exception {
        for (String path : new String[] {"/graphspaces", "/graphspaces/DEFAULT/graphs", "/auth/context", "/không có"}) {
            web.perform(get(API + path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
        web.perform(post(API + "/graphspaces/DEFAULT/graphs/x")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        web.perform(get(API + "/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.auth_enabled").value(true));
        web.perform(post(API + "/auth/login")
                        .contentType("application/json")
                        .content("{\"user_name\": \"admin\", \"user_password\": \"sai\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Tên đăng nhập hoặc mật khẩu không đúng"));
        web.perform(post(API + "/auth/login")
                        .contentType("application/json")
                        .content("{\"user_name\": \"không có\", \"user_password\": \"sai\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Tên đăng nhập hoặc mật khẩu không đúng"));
        web.perform(post(API + "/auth/login").contentType("text/plain").content("x"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Đăng xuất rồi thì phiên cũ không dùng được nữa")
    void logout() throws Exception {
        ok(get(API + "/auth/context"), null)
                .andExpect(jsonPath("$.data.actions.account").value(contains("update", "change_password")));
        send(get(API + "/auth/logout"), null).andExpect(status().isOk());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("AUT-4: đổi được thời gian tự đăng xuất trong khoảng cho phép")
    void sessionLength() throws Exception {
        ok(get(API + "/auth/session"), null)
                .andExpect(jsonPath("$.data.min_idle_seconds").value(900))
                .andExpect(jsonPath("$.data.max_idle_seconds").value(86400));
        ok(put(API + "/auth/session"), "{\"idle_timeout_seconds\": 7200}")
                .andExpect(jsonPath("$.data.idle_timeout_seconds").value(7200));
        assertThat(session.getMaxInactiveInterval()).isEqualTo(7200);
        for (int seconds : new int[] {0, 899, 86401}) {
            send(put(API + "/auth/session"), "{\"idle_timeout_seconds\": " + seconds + "}")
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("SCH-13, SCH-18, ELE-15: đổi giá trị mặc định, ghi kết quả tính ở ngoài lên đỉnh rồi xóa "
            + "trắng, đều làm được qua API")
    void computedOutside() throws Exception {
        String g = API + "/graphspaces/DEFAULT/graphs/tinh_ngoai";
        ok(post(g), "{\"nickname\": \"Tính ở ngoài\", \"schema\": \"\"}");
        ok(post(g + "/schema/groovy"), """
                {"schema-groovy": "schema.propertyKey('hạng').asInt().create(); schema.propertyKey('điểm').asDouble().writeType('OLAP_COMMON').create();
                 schema.vertexLabel('xe').properties('hạng').nullableKeys('hạng').useCustomizeStringId().create()"}""".replace("\n", " "));
        for (String id : new String[] {"a", "b"}) {
            ok(post(g + "/vertex"), "{\"label\": \"xe\", \"id\": \"" + id + "\", \"properties\": {}}");
        }
        ok(put(g + "/schema/propertykeys/hạng"), "{\"user_data\": {\"~default_value\": 3}}");
        ok(get(g + "/vertex").param("label", "xe").param("id", "a"), null)
                .andExpect(jsonPath("$.data.properties['hạng']").value(3));
        send(put(g + "/schema/propertykeys/hạng"), "{\"user_data\": {\"~default_value\": \"cao\"}}")
                .andExpect(status().isBadRequest());

        ok(get(g + "/graph_read_mode"), null);
        ok(
                put(g + "/vertices/olap"),
                "[{\"label\": \"xe\", \"id\": \"a\", \"properties\": {\"điểm\": 1.5}}, {\"label\": \"xe\", "
                        + "\"id\": \"b\", \"properties\": {\"điểm\": 2}}]");
        send(put(g + "/vertices/olap"), "[{\"label\": \"xe\", \"id\": \"a\", \"properties\": {\"hạng\": 1}}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("thuộc tính thường")));
        send(
                        put(g + "/vertices/olap"),
                        "[{\"label\": \"xe\", \"id\": \"a\", \"properties\": {\"điểm\": 9}}, {\"label\": "
                                + "\"xe\", \"id\": \"lạ\", \"properties\": {\"điểm\": 9}}]")
                .andExpect(status().isNotFound());
        send(put(g + "/vertices/olap"), "[]").andExpect(status().isBadRequest());
        ok(put(g + "/graph_read_mode"), "\"0\"");
        ok(get(g + "/vertex").param("label", "xe").param("id", "a"), null)
                .andExpect(jsonPath("$.data.properties['điểm']").value(1.5));
        ok(delete(g + "/schema/propertykeys/điểm/values"), null);
        send(delete(g + "/schema/propertykeys/hạng/values"), null).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Từ tạo đồ thị tới thêm đỉnh, cạnh qua API")
    void wholeWay() throws Exception {
        String graphs = API + "/graphspaces/DEFAULT/graphs";
        String g = graphs + "/duong_di";
        ok(post(g), "{\"nickname\": \"Đường đi\", \"schema\": \"\"}");
        send(post(g), "{\"nickname\": \"x\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Đã có đồ thị")))
                .andExpect(jsonPath("$.data").isEmpty());
        send(post(graphs + "/Viết_Hoa"), "{}").andExpect(status().isBadRequest());

        ok(
                post(g + "/schema/propertykeys"),
                "{\"name\": \"tên\", \"data_type\": \"TEXT\", \"cardinality\": \"SINGLE\"}");
        ok(
                post(g + "/schema/propertykeys"),
                "{\"name\": \"tuổi\", \"data_type\": \"INT\", \"cardinality\": \"SINGLE\"}");
        send(post(g + "/schema/propertykeys"), "{\"name\": \"x\", \"data_type\": \"LẠ\"}")
                .andExpect(status().isBadRequest());
        ok(post(g + "/schema/vertexlabels"), """
                {"name": "người", "id_strategy": "PRIMARY_KEY", "primary_keys": ["tên"], "open_label_index": true,
                 "properties": [{"name": "tên", "nullable": false}, {"name": "tuổi", "nullable": true}],
                 "property_indexes": [{"name": "theo_tuổi", "type": "RANGE", "fields": ["tuổi"]}],
                 "style": {"color": "#5c73e6", "size": "NORMAL", "display_fields": ["tên"]}}""");
        ok(post(g + "/schema/edgelabels"), """
                {"name": "quen", "edgelabel_type": "NORMAL", "source_label": "người", "target_label": "người",
                 "link_multi_times": false, "properties": []}""");
        send(post(g + "/schema/edgelabels"), "{\"name\": \"số\", \"edgelabel_type\": 1}")
                .andExpect(status().isBadRequest());
        ok(post(g + "/schema/edgelabels"), "{\"name\": \"cha\", \"edgelabel_type\": \"PARENT\"}");
        ok(post(g + "/schema/edgelabels"), """
                {"name": "con", "edgelabel_type": "SUB", "parent_label": "cha", "source_label": "người", "target_label": "người"}""");

        ok(get(g + "/schema/vertexlabels").param("page_size", "-1"), null)
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id_strategy").value("PRIMARY_KEY"))
                .andExpect(jsonPath("$.data.records[0].properties[1].data_type").value("INT"))
                .andExpect(
                        jsonPath("$.data.records[0].property_indexes[0].fields").value(contains("tuổi")))
                .andExpect(jsonPath("$.data.records[0].style.display_fields").value(contains("tên")));
        ok(get(g + "/schema/edgelabels").param("edgelabel_type", "PARENT"), null)
                .andExpect(jsonPath("$.data.records").value(hasSize(1)))
                .andExpect(jsonPath("$.data.records[0].name").value("cha"))
                .andExpect(jsonPath("$.data.records[0].children").value(contains("con")));
        ok(get(g + "/schema/propertyindexes").param("is_vertex_label", "true"), null)
                .andExpect(jsonPath("$.data.records[0].owner").value("người"))
                .andExpect(jsonPath("$.data.records[0].type").value("RANGE"));
        ok(get(g + "/schema/vertexlabels/người/link"), null)
                .andExpect(jsonPath("$.data").value(contains("quen", "con")));
        ok(post(g + "/schema/propertykeys/check_using"), "{\"names\": [\"tên\"]}")
                .andExpect(jsonPath("$.data['tên']").value(true));
        ok(get(g + "/schema/graphview"), null)
                .andExpect(jsonPath("$.data.edges[0].id").value("người-quen-người"))
                .andExpect(jsonPath("$.data.vertices[0].properties['tuổi']").value("INT"));
        send(get(g + "/schema/groovy/export"), null)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/plain"))
                .andExpect(content().string(containsString("graph.schema().vertexLabel('người')")));

        ok(post(g + "/vertex"), "{\"label\": \"người\", \"properties\": {\"tên\": \"An/Bình?\", \"tuổi\": \"30\"}}")
                .andExpect(jsonPath("$.data.vertices[0].id").value("1:An/Bình?"));
        ok(post(g + "/vertex"), "{\"label\": \"người\", \"properties\": {\"tên\": \"Chi\"}}");
        String edge = "S1:An/Bình?>1>1>>S1:Chi";
        ok(
                        post(g + "/edge"),
                        "{\"label\": \"quen\", \"source\": \"1:An/Bình?\", \"target\": \"1:Chi\", \"properties\": {}}")
                .andExpect(jsonPath("$.data.edges[0].id").value(edge))
                .andExpect(jsonPath("$.data.vertices[*].id").value(contains("1:An/Bình?", "1:Chi")));
        ok(put(g + "/vertex"), "{\"id\": \"1:An/Bình?\", \"label\": \"người\", \"properties\": {\"tuổi\": 31}}")
                .andExpect(jsonPath("$.data.vertices[0].properties['tuổi']").value(31));
        ok(get(uri(g + "/edge", "id", edge)), null)
                .andExpect(jsonPath("$.data.target").value("1:Chi"));
        ok(get(g + "/vertexlabel/người"), null)
                .andExpect(jsonPath("$.data.primaryKeys").value(contains("tên")))
                .andExpect(jsonPath("$.data.nullableProps").value(contains("tuổi")));
        ok(get(g + "/statistics"), null)
                .andExpect(jsonPath("$.data.vertex_count").value(2))
                .andExpect(jsonPath("$.data.edges.quen").value(1));
        ok(get(graphs).param("query", "đường"), null)
                .andExpect(jsonPath("$.data.records[0].statistic.vertex").value(2))
                .andExpect(jsonPath("$.data.records[0].schemaview.vertices").value(hasSize(1)));
        ok(delete(uri(g + "/edge", "id", edge)), null);
        send(delete(uri(g + "/edge", "id", edge)), null).andExpect(status().isNotFound());
        ok(delete(g), null);
        send(get(g + "/get"), null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("ING-1: nạp mỗi bộ mẫu hai lần, lần hai không đổi gì")
    void samples() throws Exception {
        String g = API + "/graphspaces/DEFAULT/graphs/mau";
        ok(post(g), "{}");
        String[][] sets = {{"kieu", "22", "40"}, {"phan_mem", "30", "49"}, {"phim", "40", "61"}};
        for (String[] set : sets) {
            for (int time = 0; time < 2; time++) {
                ok(post(g + "/sample").param("dataset", set[0]), null);
                ok(get(g + "/gremlin-query"), null)
                        .andExpect(jsonPath("$.data.vertexcount").value(Integer.valueOf(set[1])))
                        .andExpect(jsonPath("$.data.edgecount").value(Integer.valueOf(set[2])));
            }
        }
        send(post(g + "/sample").param("dataset", "../application"), null).andExpect(status().isNotFound());
        ok(delete(g), null);
    }

    @Test
    @DisplayName("GRA-6, SCH-11: mẫu schema sai thì không lưu được; tạo đồ thị theo mẫu thì có ngay schema")
    void templates() throws Exception {
        String space = API + "/graphspaces/DEFAULT";
        send(
                        post(space + "/schematemplates"),
                        "{\"name\": \"sai\", \"schema\": \"schema.vertexLabel('a').properties('b').create()\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Dòng 1")));
        ok(
                post(space + "/schematemplates"),
                "{\"name\": \"mau_mot\", \"schema\": \"schema.vertexLabel('a').create()\"}");
        ok(get(space + "/schematemplates"), null)
                .andExpect(jsonPath("$.data.records[0].schema").value("schema.vertexLabel('a').create()"))
                .andExpect(jsonPath("$.data.records[0].creator").value("admin"));
        ok(post(space + "/graphs/theo_mau"), "{\"schema\": \"mau_mot\"}");
        ok(get(space + "/graphs/theo_mau/schema/vertexlabels/a"), null)
                .andExpect(jsonPath("$.data.id_strategy").value("AUTOMATIC"));
        send(post(space + "/graphs/khong_mau"), "{\"schema\": \"không có\"}").andExpect(status().isNotFound());
        send(get(space + "/graphs/khong_mau/get"), null).andExpect(status().isNotFound());
        ok(put(space + "/schematemplates/mau_mot"), "{\"schema\": \"schema.vertexLabel('b').create()\"}");
        ok(delete(space + "/schematemplates/mau_mot"), null);
        ok(delete(space + "/graphs/theo_mau"), null);
    }
}
