package vn.graphplatform.ai.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import vn.graphplatform.ai.FakeModel;
import vn.graphplatform.ai.FakeModel.Reply;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.application.ModelSettings.Form;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.ai.gateway.integration.AiGateway.Request;
import vn.graphplatform.ai.gateway.integration.AiGateway.Sends;
import vn.graphplatform.ai.gateway.integration.AiGateway.Turn;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;
import vn.graphplatform.web.api.ErrorStatus;

@AppTest
class AiGatewayTest {
    private static final Request ASK = new Request(
            ModelPurpose.CHAT, Sends.SCHEMA, "Lời dặn", List.of(new Turn("câu trước", "đáp trước")), "Câu hỏi");

    record Person(String name, List<String> jobs) {}

    @Autowired
    AiGateway aiGateway;

    @Autowired
    ModelSettings settings;

    @Autowired
    JdbcClient sql;

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    private FakeModel fake;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeModel();
        sql.sql("delete from model_setting").update();
    }

    @AfterEach
    void stop() {
        fake.close();
        sql.sql("delete from model_setting").update();
    }

    @ParameterizedTest
    @EnumSource(Provider.class)
    @DisplayName("Gọi được cả ba loại dịch vụ, nhận chữ từng phần, gửi đủ lời dặn và các lượt trước")
    void writes(Provider provider) {
        settings.save(ModelPurpose.CHAT, fake.form(provider, true, false));
        fake.answers("Xin chào, đây là câu trả lời có dấu.");
        List<String> parts = new ArrayList<>();
        assertThat(aiGateway.write(ASK, parts::add)).isEqualTo("Xin chào, đây là câu trả lời có dấu.");
        assertThat(parts).hasSizeGreaterThan(2);
        assertThat(String.join("", parts)).isEqualTo("Xin chào, đây là câu trả lời có dấu.");
        assertThat(fake.received).hasSize(1);
        assertThat(fake.last().text()).contains("Lời dặn", "câu trước", "đáp trước", "Câu hỏi");
        assertThat(fake.last().key()).isEqualTo("khoa-bi-mat-123");
        assertThat(fake.last().body().path("model").asString()).isEqualTo("mô-hình-thử");
    }

    @ParameterizedTest
    @EnumSource(Provider.class)
    @DisplayName("Nhận về một mẫu đã điền; dịch vụ không hiểu cách bắt đúng mẫu thì gửi lại cách đơn giản và nhớ luôn")
    void fills(Provider provider) {
        settings.save(ModelPurpose.CHAT, fake.form(provider, true, false));
        String json = "{\"jobs\": [\"kế toán\", \"lái xe\"], \"name\": \"An\"}";
        fake.answers(json);
        assertThat(aiGateway.fill(ASK, Person.class)).isEqualTo(new Person("An", List.of("kế toán", "lái xe")));
        assertThat(fake.received).hasSize(1).allMatch(FakeModel.Received::structured);

        fake.answers(request -> request.structured()
                ? Reply.error(400, "response_format is not supported")
                : Reply.text("```json\n" + json + "\n```"));
        assertThat(aiGateway.fill(ASK, Person.class).name()).isEqualTo("An");
        assertThat(aiGateway.fill(ASK, Person.class).name()).isEqualTo("An");
        assertThat(fake.received.stream().map(FakeModel.Received::structured)).containsExactly(true, false, false);
    }

    @Test
    @DisplayName("Mẫu điền sai thì hỏi lại một lần, vẫn sai thì báo lỗi")
    void retriesBadForms() {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        fake.answers(
                _ -> Reply.text(fake.received.size() == 1 ? "không phải JSON" : "{\"name\": \"An\", \"jobs\": []}"));
        assertThat(aiGateway.fill(ASK, Person.class).name()).isEqualTo("An");
        fake.answers("không phải JSON");
        assertThatThrownBy(() -> aiGateway.fill(ASK, Person.class)).hasMessageContaining("không đúng mẫu");
        assertThat(fake.received).hasSize(2);
    }

    @Test
    @DisplayName("Bỏ phần suy nghĩ của mô hình, kể cả khi dấu <think> bị cắt làm nhiều khúc")
    void dropsThoughts() {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        fake.answers("<think>\nĐể xem… 1 < 2\n</think>\n\nBằng 2");
        List<String> parts = new ArrayList<>();
        assertThat(aiGateway.write(ASK, parts::add)).isEqualTo("Bằng 2");
        assertThat(String.join("", parts)).isEqualTo("Bằng 2");
        fake.answers("<b>Đậm</b>");
        assertThat(aiGateway.write(ASK, _ -> {})).isEqualTo("<b>Đậm</b>");
    }

    @ParameterizedTest
    @EnumSource(Provider.class)
    @DisplayName("Câu trả lời bị cắt, bị từ chối hoặc trống thì báo lỗi chứ không đưa ra như câu trả lời thật")
    void checksHowItFinished(Provider provider) {
        settings.save(ModelPurpose.CHAT, fake.form(provider, true, false));
        boolean claude = provider == Provider.ANTHROPIC;
        fake.answers(_ -> new Reply(200, "Mới được nửa", claude ? "max_tokens" : "length"));
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {})).hasMessageContaining("quá dài");
        fake.answers(_ -> new Reply(200, "Không", claude ? "refusal" : "content_filter"));
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {})).hasMessageContaining("từ chối");
        fake.answers("  ");
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {})).hasMessageContaining("không trả lời gì");
    }

    @ParameterizedTest
    @CsvSource({
        "401, 502, không nhận khóa",
        "403, 502, không nhận khóa",
        "404, 502, không có mô hình",
        "429, 429, hết hạn mức",
        "400, 502, từ chối yêu cầu",
        "413, 502, dài quá sức đọc",
        "500, 502, đang gặp lỗi"
    })
    @DisplayName("Lỗi của dịch vụ AI: nói rõ nguyên nhân, không trả mã 401 ra ngoài, không chép lại khóa")
    void explainsErrors(int theirs, int ours, String message) {
        for (Provider provider : List.of(Provider.OPENAI, Provider.ANTHROPIC)) {
            settings.save(ModelPurpose.CHAT, fake.form(provider, true, false));
            fake.answers(_ -> Reply.error(
                    theirs,
                    theirs == 401
                            ? "Incorrect API key provided: khoa-bi-mat-123"
                            : theirs == 413 ? "prompt is longer than the context length" : "sai"));
            assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {}))
                    .hasMessageContaining(message)
                    .hasMessageNotContaining("khoa-bi-mat")
                    .extracting(e -> ErrorStatus.of(((DomainException) e).code()))
                    .isEqualTo(HttpStatus.valueOf(ours));
        }
    }

    @Test
    @DisplayName("Không nối được tới dịch vụ AI, hoặc ở đó không phải dịch vụ AI, thì báo rõ")
    void unreachable() {
        settings.save(ModelPurpose.CHAT, new Form(Provider.OLLAMA, "http://127.0.0.1:1/v1", "m", null, true, false));
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {}))
                .hasMessageContaining("Không nối được")
                .hasMessageContaining("127.0.0.1:1");
    }

    @Test
    @DisplayName("Người dùng bỏ đi giữa chừng thì lỗi của bên nhận được giữ nguyên, không bị coi là lỗi của mô hình")
    void stopsWhenNobodyListens() {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        fake.answers("Một câu trả lời khá là dài");
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {
                    throw new IllegalStateException("đi rồi");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("đi rồi");
    }

    @Test
    @DisplayName("Đổi chữ thành vector: đúng thứ tự gửi vào, độ dài bằng 1")
    void embeds() {
        settings.save(ModelPurpose.EMBEDDING, fake.form(Provider.OPENAI, true, true));
        List<float[]> vectors = aiGateway.embed(List.of("con mèo", "con mèo đen", "hợp đồng thuê nhà"));
        assertThat(vectors)
                .hasSize(3)
                .allSatisfy(vector -> assertThat(dot(vector, vector)).isBetween(0.999, 1.001));
        assertThat(dot(vectors.get(0), vectors.get(1))).isGreaterThan(dot(vectors.get(0), vectors.get(2)));
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    @Test
    @DisplayName("AI-5: mặc định là tắt, chưa bật thì không gửi gì; bật rồi vẫn phải "
            + "cho phép riêng mới gửi nội dung dữ liệu")
    void sendsNothingUnlessAllowed() {
        Request withData = new Request(ModelPurpose.CHAT, Sends.DATA, "Lời dặn", "Câu hỏi");
        assertThatThrownBy(() -> aiGateway.write(ASK, _ -> {})).hasMessageContaining("chưa bật mô hình");
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, false, true));
        for (Request request : List.of(ASK, withData)) {
            assertThatThrownBy(() -> aiGateway.write(request, _ -> {})).hasMessageContaining("chưa bật mô hình");
        }
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        assertThatThrownBy(() -> aiGateway.write(withData, _ -> {})).hasMessageContaining("chưa cho gửi nội dung");
        assertThatThrownBy(() -> aiGateway.fill(withData, Person.class)).hasMessageContaining("chưa cho gửi nội dung");
        assertThatThrownBy(() -> aiGateway.embed(List.of("x"))).hasMessageContaining("chưa bật mô hình");
        assertThat(fake.received).isEmpty();
        aiGateway.write(ASK, _ -> {});
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, true));
        aiGateway.write(withData, _ -> {});
        assertThat(fake.received).hasSize(2);
    }

    @Test
    @DisplayName("Mô hình chạy bằng Ollama được dặn đừng suy nghĩ thành lời, vì trên máy thường thì phải chờ "
            + "nhiều phút; dịch vụ khác thì để nguyên")
    void ollamaAnswersStraightAway() {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OLLAMA, true, false));
        aiGateway.write(ASK, _ -> {});
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        aiGateway.write(ASK, _ -> {});
        assertThat(fake.received)
                .extracting(request -> request.body().path("reasoning_effort").asString(""))
                .containsExactly("none", "");
    }

    @Test
    @DisplayName("Việc chưa chọn mô hình riêng thì dùng mô hình trò chuyện; đã chọn riêng mà tắt thì là tắt")
    void fallsBackToChat() {
        settings.save(ModelPurpose.CHAT, fake.form(Provider.OPENAI, true, false));
        assertThat(aiGateway.name(ModelPurpose.QUERY)).contains("mô-hình-thử");
        assertThat(aiGateway.name(ModelPurpose.EMBEDDING)).isEmpty();
        settings.save(ModelPurpose.QUERY, new Form(Provider.OLLAMA, null, "qwen3", null, true, false));
        assertThat(aiGateway.name(ModelPurpose.QUERY)).contains("qwen3");
        settings.save(ModelPurpose.QUERY, new Form(Provider.OLLAMA, null, "qwen3", null, false, false));
        assertThat(aiGateway.name(ModelPurpose.QUERY)).isEmpty();
        settings.delete(ModelPurpose.QUERY);
        assertThat(aiGateway.name(ModelPurpose.QUERY)).contains("mô-hình-thử");
    }

    @Test
    @DisplayName("AI-4: khóa dịch vụ nằm trong cơ sở dữ liệu ở dạng mã hóa, không trả "
            + "ra API, và phải nhập lại khi đổi địa chỉ")
    void keepsTheKeySecret() throws Exception {
        String url = "/api/v1.3/settings/ai";
        String body = """
                {"provider": "OPENAI", "base_url": "%s/v1/", "model": "m", "key": %s, "enabled": true, "share_data": false}""";
        web.perform(put(url + "/models/CHAT")
                        .with(people.as("admin"))
                        .contentType("application/json")
                        .content(body.formatted(fake.address(), "\"khoa-bi-mat-123\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.has_key").value(true))
                .andExpect(jsonPath("$.data.base_url").value(fake.address() + "/v1"));
        String seen = web.perform(get(url).with(people.as("admin")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(seen).contains("\"has_key\":true").doesNotContain("khoa-bi-mat", "secret");
        String saved = sql.sql("select secret from model_setting where purpose = 'CHAT'")
                .query(String.class)
                .single();
        assertThat(saved).isNotBlank().doesNotContain("khoa-bi-mat");

        // Không gửi khóa lên nghĩa là giữ khóa cũ, nhưng chỉ khi vẫn gọi tới đúng chỗ cũ.
        web.perform(post(url + "/models/CHAT/test")
                        .with(people.as("admin"))
                        .contentType("application/json")
                        .content(body.formatted(fake.address(), "null")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duration_ms").isNumber());
        assertThat(fake.last().key()).isEqualTo("khoa-bi-mat-123");
        web.perform(post(url + "/models/CHAT/test")
                        .with(people.as("admin"))
                        .contentType("application/json")
                        .content(body.formatted("http://127.0.0.1:9", "null")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Đã đổi dịch vụ hoặc địa chỉ, hãy nhập lại khóa"));
    }

    @Test
    @DisplayName("Đang dùng dịch vụ có khóa mà chuyển sang Ollama thì không đòi khóa, khóa cũ bị bỏ chứ không gửi đi")
    void movesToOllamaWithoutKey() {
        settings.save(
                ModelPurpose.CHAT,
                new Form(Provider.OPENAI, fake.address() + "/v1", "m", "khoa-bi-mat-123", true, true));
        assertThat(settings.save(
                                ModelPurpose.CHAT,
                                new Form(Provider.OLLAMA, fake.address() + "/v1", "m", null, true, true))
                        .secret())
                .isNull();
        aiGateway.write(ASK, _ -> {});
        assertThat(fake.last().key()).isNotEqualTo("khoa-bi-mat-123");
        assertThatThrownBy(() ->
                        settings.save(ModelPurpose.CHAT, new Form(Provider.ANTHROPIC, null, "m", null, true, true)))
                .hasMessageContaining("cần có khóa");
    }

    @Test
    @DisplayName("Chỉ quản trị hệ thống xem và đổi được cấu hình AI")
    void onlySuperAdmin() throws Exception {
        people.add("quan_tri_khong_gian", "DEFAULT", null);
        web.perform(get("/api/v1.3/settings/ai").with(people.as("quan_tri_khong_gian")))
                .andExpect(status().isForbidden());
        web.perform(put("/api/v1.3/settings/ai/mcp")
                        .with(people.as("quan_tri_khong_gian"))
                        .contentType("application/json")
                        .content("{\"open\": true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sửa lời dặn rồi quay về bản có sẵn")
    void customizesPrompts() throws Exception {
        String url = "/api/v1.3/settings/ai/prompts/QUERY";
        web.perform(put(url).with(people.as("admin"))
                        .contentType("application/json")
                        .content("{\"content\": \"Chỉ viết Cypher\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customized").value(true))
                .andExpect(jsonPath("$.data.content").value("Chỉ viết Cypher"));
        web.perform(put(url).with(people.as("admin"))
                        .contentType("application/json")
                        .content("{\"content\": \"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customized").value(false))
                .andExpect(jsonPath("$.data.content").isNotEmpty());
    }

    @Test
    @DisplayName("Cấu hình sai thì báo ngay lúc lưu")
    void checksForms() {
        assertThatThrownBy(() ->
                        settings.save(ModelPurpose.EMBEDDING, new Form(Provider.ANTHROPIC, null, "m", "k", true, true)))
                .hasMessageContaining("không có mô hình đổi chữ");
        assertThatThrownBy(() ->
                        settings.save(ModelPurpose.CHAT, new Form(Provider.ANTHROPIC, null, "m", null, true, true)))
                .hasMessageContaining("cần có khóa");
        assertThatThrownBy(
                        () -> settings.save(ModelPurpose.CHAT, new Form(Provider.OPENAI, null, " ", "k", true, true)))
                .hasMessageContaining("tên mô hình");
        assertThatThrownBy(() -> settings.save(
                        ModelPurpose.CHAT, new Form(Provider.OPENAI, null, "m", "khóa có dấu", true, true)))
                .hasMessageContaining("hãy chép lại");
        for (String address :
                List.of("ftp://x/v1", "x", "http://", "https://a:b@x/v1", "https://x/v1?key=1", "http://a b/")) {
            assertThatThrownBy(() ->
                            settings.save(ModelPurpose.CHAT, new Form(Provider.OPENAI, address, "m", "k", true, true)))
                    .hasMessageContaining("Địa chỉ dịch vụ");
        }
    }
}
