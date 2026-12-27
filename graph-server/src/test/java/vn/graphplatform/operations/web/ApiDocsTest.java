package vn.graphplatform.operations.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Tài liệu API sinh từ mã nguồn. */
@AppTest
class ApiDocsTest {
    private static final String CYPHER = "$.paths['/api/v1.3/graphspaces/{space}/graphs/{graph}/cypher'].post";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Test
    @DisplayName(
            "OPS-10: người đã đăng nhập xem được tài liệu API; mỗi địa chỉ ghi tên việc, ai gọi được, và nằm đúng nhóm")
    void document() throws Exception {
        people.account("lap.trinh");
        String text = web.perform(get("/api/openapi").with(people.as("lap.trinh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(CYPHER + ".summary").value("Chạy Cypher"))
                .andExpect(jsonPath(CYPHER + ".tags[0]").value("Truy vấn"))
                .andExpect(
                        jsonPath(CYPHER + ".description").value("Ai gọi được: người được chạy truy vấn và thuật toán."))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        List<Map<String, Object>> all = JsonPath.read(text, "$.paths.*.*");
        assertThat(all).hasSizeGreaterThan(120).allSatisfy(operation -> {
            assertThat((String) operation.get("description")).startsWith("Ai gọi được: ");
        });
        List<String> areas = JsonPath.read(text, "$.tags[*].name");
        assertThat(areas)
                .startsWith("Tài khoản và quyền", "Không gian và đồ thị")
                .endsWith("AI", "Vận hành");
        List<String> paging = JsonPath.read(text, "$.paths['/api/v1.3/auth/users'].get.parameters[*].name");
        assertThat(paging).containsExactlyInAnyOrder("query", "page_no", "page_size");
        assertThat(text).contains("user_password").doesNotContain("userPassword");
    }

    @Test
    @DisplayName("OPS-10: chưa đăng nhập thì không xem được tài liệu API")
    void hidden() throws Exception {
        web.perform(get("/api/openapi")).andExpect(status().isUnauthorized());
        web.perform(get("/api/docs")).andExpect(status().isUnauthorized());
    }
}
