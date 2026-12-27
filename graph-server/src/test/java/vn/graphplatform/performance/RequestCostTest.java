package vn.graphplatform.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Mỗi yêu cầu chỉ hỏi SQL những gì cần, mà đổi quyền vẫn có tác dụng ngay. */
@AppTest
class RequestCostTest {
    private static final String GRAPHS = "/api/v1.3/graphspaces/DEFAULT/graphs";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    JdbcClient sql;

    @AfterEach
    void clean() throws Exception {
        for (String name : sql.sql("select name from graph where name like 'dem\\_%' escape '\\'")
                .query(String.class)
                .list()) {
            send(delete(GRAPHS + "/" + name), null, "admin").andExpect(status().isOk());
        }
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String username) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(username)));
    }

    private void graphs(String prefix, int from, int to) throws Exception {
        for (int i = from; i < to; i++) {
            send(post(GRAPHS + "/" + prefix + i), "{\"nickname\": \"" + prefix + i + "\", \"schema\": \"\"}", "admin")
                    .andExpect(status().isOk());
        }
    }

    /** Những câu SQL mà chính luồng này gửi đi. Tác vụ nền của bài khác thì không tính. */
    private List<String> asked(MockHttpServletRequestBuilder request, String username) throws Exception {
        MockHttpServletRequestBuilder ready = request.with(people.as(username));
        Logger logger = (Logger) LoggerFactory.getLogger(JdbcTemplate.class);
        // Lần đầu còn phải nạp những thứ sau đó được nhớ lại, nên không tính.
        web.perform(ready).andExpect(status().isOk());
        ListAppender<ILoggingEvent> seen = new ListAppender<>();
        Level before = logger.getLevel();
        seen.start();
        logger.addAppender(seen);
        logger.setLevel(Level.DEBUG);
        try {
            web.perform(ready).andExpect(status().isOk());
        } finally {
            logger.setLevel(before);
            logger.detachAppender(seen);
        }
        String me = Thread.currentThread().getName();
        return seen.list.stream()
                .filter(event -> event.getThreadName().equals(me))
                .map(ILoggingEvent::getFormattedMessage)
                .filter(message -> message.startsWith("Executing prepared SQL statement"))
                .toList();
    }

    @Test
    @DisplayName("Liệt kê đồ thị: nhiều đồ thị hơn không làm tăng số câu SQL, với cả quản trị lẫn người chỉ được xem")
    void listing() throws Exception {
        people.add("xem.nhieu", "DEFAULT", "Người xem");
        graphs("dem_a", 0, 2);
        int admin = asked(get(GRAPHS).param("page_size", "100"), "admin").size();
        int reader = asked(get(GRAPHS).param("page_size", "100"), "xem.nhieu").size();
        graphs("dem_b", 0, 6);
        assertThat(asked(get(GRAPHS).param("page_size", "100"), "admin"))
                .hasSize(admin)
                .hasSizeLessThan(10);
        assertThat(asked(get(GRAPHS).param("page_size", "100"), "xem.nhieu"))
                .hasSize(reader)
                .hasSizeLessThan(12);
    }

    @Test
    @DisplayName("Liệt kê tài khoản và nguồn dữ liệu: nhiều dòng hơn không làm tăng số câu SQL")
    void otherLists() throws Exception {
        String users = "/api/v1.3/auth/users";
        String sources = "/api/v1.3/graphspaces/DEFAULT/datasources";
        for (int round = 0, before = 0, sourcesBefore = 0; round < 2; round++) {
            for (int i = 0; i < 5; i++) {
                people.add("dem.nguoi" + round + i, "DEFAULT", "Người xem");
                sql.sql("insert into datasource (space, name, type, config, creator, created_at, updated_at) "
                                + "values ('DEFAULT', ?, 'FILE', '{}', 'admin', current_timestamp, current_timestamp)")
                        .param("đếm " + round + i)
                        .update();
            }
            int now = asked(get(users).param("page_size", "100"), "admin").size();
            int sourcesNow =
                    asked(get(sources).param("page_size", "100"), "admin").size();
            if (round == 1) {
                assertThat(List.of(now, sourcesNow)).containsExactly(before, sourcesBefore);
            }
            before = now;
            sourcesBefore = sourcesNow;
        }
        send(get(users + "?query=dem.nguoi00"), null, "admin")
                .andExpect(jsonPath("$.data.records[0].spaces[0].space").value("DEFAULT"));
        sql.sql("delete from datasource where name like 'đếm %'").update();
        sql.sql("delete from account where username like 'dem.nguoi%'").update();
    }

    @Test
    @DisplayName("Chạy một câu truy vấn: tài khoản chỉ đọc một lần, lịch sử và nhật ký không bắt người dùng chờ")
    void query() throws Exception {
        graphs("dem_c", 0, 1);
        List<String> asked = asked(
                post(GRAPHS + "/dem_c0/cypher").contentType("application/json").content("{\"content\": \"RETURN 1\"}"),
                "admin");
        assertThat(asked)
                .noneMatch(statement -> statement.contains("query_history") || statement.contains("audit_log"))
                .hasSizeLessThan(6);
        assertThat(asked.stream()
                        .filter(statement -> statement.toLowerCase().contains("from \"account\"")
                                || statement.contains("from account"))
                        .count())
                .isLessThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Câu vừa chạy hiện ngay trong lịch sử và trong nhật ký, kể cả khi 200 câu dồn tới cùng lúc")
    void seenAtOnce() throws Exception {
        graphs("dem_d", 0, 1);
        for (int i = 1; i <= 5; i++) {
            send(post(GRAPHS + "/dem_d0/cypher"), "{\"content\": \"RETURN " + i + "\"}", "admin")
                    .andExpect(status().isOk());
            send(get(GRAPHS + "/dem_d0/execute-histories?type=7"), null, "admin")
                    .andExpect(jsonPath("$.data.total").value(i))
                    .andExpect(jsonPath("$.data.records[0].content").value("RETURN " + i));
            send(get("/api/v1.3/operations/audit?graph=dem_d0&action=Chạy Cypher"), null, "admin")
                    .andExpect(jsonPath("$.data.total").value(i));
        }
        IntStream.range(0, 200).parallel().forEach(i -> {
            try {
                send(post(GRAPHS + "/dem_d0/cypher"), "{\"content\": \"RETURN 'dồn " + i + "'\"}", "admin");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        send(get(GRAPHS + "/dem_d0/execute-histories?type=7"), null, "admin")
                .andExpect(jsonPath("$.data.total").value(205));
        send(get("/api/v1.3/operations/audit?graph=dem_d0&action=Chạy Cypher"), null, "admin")
                .andExpect(jsonPath("$.data.total").value(205));
    }

    @Test
    @DisplayName("Lịch sử không phình mãi: luôn còn ít nhất 500 lần chạy gần nhất, và không quá xa con số đó")
    void trimmed() throws Exception {
        graphs("dem_g", 0, 1);
        for (int i = 0; i < 750; i++) {
            send(post(GRAPHS + "/dem_g0/cypher"), "{\"content\": \"RETURN " + i + "\"}", "admin");
        }
        send(get(GRAPHS + "/dem_g0/execute-histories?type=7"), null, "admin")
                .andExpect(jsonPath("$.data.records[0].content").value("RETURN 749"));
        assertThat(sql.sql("select count(*) from query_history where content like 'RETURN %' and "
                                + "graph_id = (select id from graph where name = 'dem_g0')")
                        .query(Long.class)
                        .single())
                .isBetween(500L, 700L);
    }

    @Test
    @DisplayName("AUT-12: đổi quyền hoặc khóa tài khoản là yêu cầu ngay sau đó đã theo quyền mới")
    void permissionsAreFresh() throws Exception {
        graphs("dem_e", 0, 1);
        String cypher = GRAPHS + "/dem_e0/cypher";
        String write = "{\"content\": \"RETURN 1\"}";
        people.account("doi.quyen");
        send(get(GRAPHS + "/dem_e0/get"), null, "doi.quyen").andExpect(status().isForbidden());
        people.add("doi.quyen", "DEFAULT", null);
        send(post(cypher), write, "doi.quyen").andExpect(status().isOk());
        send(get(GRAPHS + "/dem_e0/get"), null, "doi.quyen").andExpect(status().isOk());
        sql.sql("delete from member where account_id = (select id from account where username = 'doi.quyen')")
                .update();
        send(post(cypher), write, "doi.quyen").andExpect(status().isForbidden());
        people.add("doi.quyen", "DEFAULT", null);
        send(post(cypher), write, "doi.quyen").andExpect(status().isOk());
        sql.sql("update account set disabled = true where username = 'doi.quyen'")
                .update();
        send(post(cypher), write, "doi.quyen").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Xóa tài khoản thì lịch sử truy vấn đi theo, người sau trùng tên không thấy được; xóa đồ thị cũng vậy")
    void forgotten() throws Exception {
        graphs("dem_f", 0, 1);
        people.add("trung.ten", "DEFAULT", null);
        send(post(GRAPHS + "/dem_f0/cypher"), "{\"content\": \"RETURN 'chuyện riêng'\"}", "trung.ten")
                .andExpect(status().isOk());
        String history = GRAPHS + "/dem_f0/execute-histories?type=7";
        send(get(history), null, "trung.ten")
                .andExpect(jsonPath("$.data.records[0].content").value(containsString("chuyện riêng")));
        send(delete("/api/v1.3/auth/users/trung.ten"), null, "admin").andExpect(status().isOk());
        people.add("trung.ten", "DEFAULT", null);
        send(get(history), null, "trung.ten").andExpect(jsonPath("$.data.total").value(0));

        send(post(GRAPHS + "/dem_f0/cypher"), "{\"content\": \"RETURN 1\"}", "admin")
                .andExpect(status().isOk());
        send(get(history), null, "admin").andExpect(jsonPath("$.data.total").value(1));
        send(delete(GRAPHS + "/dem_f0"), null, "admin").andExpect(status().isOk());
        assertThat(sql.sql("select count(*) from query_history where content = 'RETURN ''chuyện riêng'''")
                        .query(Long.class)
                        .single())
                .isZero();
    }
}
