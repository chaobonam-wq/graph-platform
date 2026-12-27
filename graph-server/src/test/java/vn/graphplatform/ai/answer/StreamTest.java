package vn.graphplatform.ai.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ai.Company;
import vn.graphplatform.ai.FakeModel;
import vn.graphplatform.ai.FakeModel.Reply;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.support.People;
import vn.graphplatform.support.PortTest;
import vn.graphplatform.support.Visitor;

/**
 * Câu trả lời gửi dần qua mạng thật: việc chạy trên luồng khác luồng nhận yêu cầu, nên đăng nhập kiểu nào cũng phải
 * thử.
 */
@PortTest
class StreamTest {
    @LocalServerPort
    int port;

    @Autowired
    Company company;

    @Autowired
    ModelSettings settings;

    @Autowired
    People people;

    @Autowired
    JdbcClient sql;

    @Autowired
    JsonMapper json;

    private FakeModel fake;
    private Graph graph;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeModel();
        sql.sql("delete from model_setting").update();
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, true));
        graph = company.create();
        people.add("dong-chay", "DEFAULT", "Người xem");
        fake.answers(request -> Reply.text(
                request.structured()
                        ? "{\"question\": \"An làm ở đâu?\", \"names\": [\"An\"]}"
                        : request.text().contains("# Nguồn")
                                ? "An làm ở Sao Mai [1]."
                                : "MATCH (n:người)-[:làm_ở]->(c) RETURN n.tên AS tên, c.tên AS nơi LIMIT 5"));
    }

    @AfterEach
    void stop() {
        fake.close();
        sql.sql("delete from model_setting").update();
    }

    private String url(String path) {
        return "/graphspaces/DEFAULT/graphs/" + graph.name() + path;
    }

    private List<JsonNode> events(HttpResponse<String> answer) {
        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(200);
        assertThat(answer.headers().firstValue("Content-Type").orElseThrow()).startsWith("text/event-stream");
        return answer.body()
                .lines()
                .filter(line -> line.startsWith("data:"))
                .map(line -> json.readTree(line.substring(5)))
                .toList();
    }

    @Test
    @DisplayName(
            "Hỏi đáp gửi dần được cả khi đăng nhập trên trình duyệt lẫn khi dùng API token; chưa đăng nhập thì không")
    void answers() throws Exception {
        Visitor browser = Visitor.signIn(port, "dong-chay");
        Visitor program =
                Visitor.withToken(port, browser.newToken().path("secret").asString());
        Map<String, ?> body = Map.of("question", "An làm ở đâu?", "mode", "BOTH");
        for (Visitor visitor : List.of(browser, program)) {
            List<JsonNode> events = events(visitor.post(url("/answers/stream"), body));
            assertThat(events)
                    .extracting(event -> event.path("type").asString())
                    .startsWith("step")
                    .contains("sources", "delta")
                    .endsWith("result");
            assertThat(events.getLast().path("answer").asString()).isEqualTo("An làm ở Sao Mai [1].");
        }
        assertThat(Visitor.nobody(port).post(url("/answers/stream"), body).statusCode())
                .isEqualTo(401);
        // Trả lời dần không làm mất phiên đang đăng nhập.
        assertThat(browser.get("/auth/context").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("Viết câu truy vấn cũng gửi dần, và lỗi của dịch vụ mô hình thành phần cuối của dòng trả lời")
    void queries() throws Exception {
        Visitor browser = Visitor.signIn(port, "dong-chay");
        List<JsonNode> events = events(
                browser.post(url("/text2gql/stream"), Map.of("question", "Ai làm ở đâu?", "language", "cypher")));
        assertThat(events.getLast().path("type").asString()).isEqualTo("result");
        assertThat(events.getLast().path("valid").asBoolean()).isTrue();
        fake.answers(_ -> Reply.error(500, "hỏng rồi"));
        List<JsonNode> failed = events(
                browser.post(url("/text2gql/stream"), Map.of("question", "Ai làm ở đâu?", "language", "cypher")));
        assertThat(failed.getLast().path("type").asString()).isEqualTo("error");
        assertThat(failed.getLast().path("message").asString()).isNotBlank();
    }

    @Test
    @DisplayName("Người hỏi bỏ đi giữa chừng thì những lần gọi sau vẫn trả lời bình thường")
    void leaves() throws Exception {
        Visitor browser = Visitor.signIn(port, "dong-chay");
        for (int i = 0; i < 3; i++) {
            Thread asking = Thread.ofVirtual().start(() -> {
                try {
                    browser.post(url("/answers/stream"), Map.of("question", "An làm ở đâu?", "mode", "BOTH"));
                } catch (IOException | InterruptedException e) {
                    // Đúng như dự định.
                }
            });
            Thread.sleep(30);
            asking.interrupt();
            asking.join();
        }
        assertThat(events(browser.post(url("/answers/stream"), Map.of("question", "An làm ở đâu?", "mode", "BOTH")))
                        .getLast()
                        .path("type")
                        .asString())
                .isEqualTo("result");
    }
}
