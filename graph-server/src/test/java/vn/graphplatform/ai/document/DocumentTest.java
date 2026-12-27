package vn.graphplatform.ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import vn.graphplatform.ai.Company;
import vn.graphplatform.ai.FakeModel;
import vn.graphplatform.ai.FakeModel.Reply;
import vn.graphplatform.ai.document.application.DocumentSearch;
import vn.graphplatform.ai.document.application.DocumentSearch.Found;
import vn.graphplatform.ai.document.application.DocumentSearch.Result;
import vn.graphplatform.ai.document.application.DocumentService;
import vn.graphplatform.ai.document.domain.Document;
import vn.graphplatform.ai.document.domain.TextSplitter;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;
import vn.graphplatform.task.api.BackgroundTasks;
import vn.graphplatform.task.model.Task;

@AppTest
class DocumentTest {
    @Autowired
    Company company;

    @Autowired
    DocumentService documents;

    @Autowired
    DocumentSearch search;

    @Autowired
    ModelSettings settings;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    BackgroundTasks tasks;

    @Autowired
    JdbcClient sql;

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    private FakeModel fake;
    private Graph graph;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeModel();
        sql.sql("delete from model_setting").update();
        graph = company.create();
    }

    @AfterEach
    void stop() {
        fake.close();
        sql.sql("delete from model_setting").update();
    }

    private Document add(String name, String text) {
        return documents.add(graph, name, text.getBytes(StandardCharsets.UTF_8), false);
    }

    private List<String> names(Result result) {
        return result.found().stream().map(Found::document).toList();
    }

    private Task waitForVectors() throws InterruptedException {
        long end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < end) {
            Task task = tasks.last(graph, "document").orElseThrow();
            if (task.status().finished()) {
                return task;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Chờ quá lâu");
    }

    @Test
    @DisplayName("Tìm theo từ được ngay, không cần AI: đúng dấu đứng trước, gõ không "
            + "dấu cũng ra, cặp từ đáng giá hơn từ rời")
    void findsByWords() {
        add("nghi-phep.txt", "Nhân viên được nghỉ phép mười hai ngày mỗi năm. Đơn xin nghỉ gửi trước ba ngày.");
        add("luong.txt", "Lương được trả vào ngày mùng năm. Thưởng tính theo quý.");
        add("an-toan.txt", "Phép đo điện trở phải làm khi đã ngắt nguồn. Nghỉ giữa giờ mười phút.");
        assertThat(names(search.search(graph, "nghỉ phép", 10)))
                .startsWith("nghi-phep.txt")
                .contains("an-toan.txt");
        assertThat(names(search.search(graph, "nghi phep", 10))).startsWith("nghi-phep.txt");
        assertThat(names(search.search(graph, "thưởng", 10))).containsExactly("luong.txt");
        assertThat(names(search.search(graph, "máy bay", 10))).isEmpty();
        assertThat(names(search.search(graph, "?!…", 10))).isEmpty();
        assertThat(search.search(graph, "nghỉ phép", 10).wordsOnly()).contains("chưa bật mô hình");
        assertThat(fake.received).isEmpty();
    }

    @Test
    @DisplayName("Tính vector ở nền rồi tìm được theo nghĩa; dịch vụ hỏng thì vẫn tìm theo từ và nói rõ")
    void findsByMeaning() throws Exception {
        settings.save(ModelPurpose.EMBEDDING, fake.form(Provider.OPENAI, true, true));
        add("meo.txt", "Con mèo nằm ngủ trên mái nhà.");
        add("thue.txt", "Hợp đồng thuê kho bãi có hiệu lực hai năm.");
        assertThat(waitForVectors().status()).isEqualTo(Task.Status.SUCCESS);
        Result result = search.search(graph, "mèo ngủ", 10);
        assertThat(result.wordsOnly()).isNull();
        // Tìm theo nghĩa luôn xếp hạng mọi đoạn, nên cả hai tài liệu đều có, tài liệu gần nhất đứng đầu.
        assertThat(names(result)).containsExactly("meo.txt", "thue.txt");

        fake.answers(_ -> Reply.error(500, "hỏng"));
        Result again = search.search(graph, "mèo ngủ", 10);
        assertThat(names(again)).containsExactly("meo.txt");
        assertThat(again.wordsOnly()).contains("đang gặp lỗi");
    }

    @Test
    @DisplayName("Đổi mô hình tạo vector thì phải tính lại; tính dở mà hỏng thì lần sau làm tiếp phần còn thiếu")
    void embedsAgainForAnotherModel() throws Exception {
        String url = "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + "/documents";
        settings.save(ModelPurpose.EMBEDDING, fake.form(Provider.OPENAI, true, true));
        String text = IntStream.range(0, 3_000)
                .mapToObj(i -> "Câu số " + i + " nói về việc thứ " + i % 17 + ".")
                .collect(Collectors.joining(" "));
        Document document = add("dai.txt", text);
        assertThat(document.chunks()).isGreaterThan(80);
        waitForVectors();
        settings.save(
                ModelPurpose.EMBEDDING,
                new ModelSettings.Form(Provider.OPENAI, fake.address() + "/v1", "mô-hình-khác", "k", true, true));
        assertThat(search.search(graph, "việc", 3).wordsOnly()).contains("chưa được tính vector");

        fake.answers(_ -> fake.received.size() > 1 ? Reply.error(400, "hết tiền") : Reply.text(""));
        web.perform(post(url + "/vectors").with(people.as("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task_id").isNumber());
        assertThat(waitAsSystem().status()).isEqualTo(Task.Status.FAILED);
        web.perform(get(url).with(people.as("admin")))
                .andExpect(jsonPath("$.data.records[0].vectors").value(32))
                .andExpect(jsonPath("$.data.records[0].problem").value("Dịch vụ AI từ chối yêu cầu: hết tiền"));
        fake.answers("");
        web.perform(post(url + "/vectors").with(people.as("admin"))).andExpect(status().isOk());
        assertThat(waitAsSystem().status()).isEqualTo(Task.Status.SUCCESS);
        web.perform(get(url).with(people.as("admin")))
                .andExpect(jsonPath("$.data.records[0].vectors").value(document.chunks()))
                .andExpect(jsonPath("$.data.records[0].problem").isEmpty());
        web.perform(post(url + "/vectors").with(people.as("admin"))).andExpect(status().isBadRequest());
        assertThat(fake.received.stream()
                        .mapToInt(request -> request.body().path("input").size())
                        .sum())
                .isEqualTo(document.chunks() - 32);
    }

    private Task waitAsSystem() throws Exception {
        return vn.graphplatform.auth.api.CurrentUser.asSystem(this::waitForVectors);
    }

    @Test
    @DisplayName("Thay, xóa tài liệu thì kết quả tìm đổi theo ngay; đồ thị khác không "
            + "tìm thấy; xóa đồ thị thì tài liệu mất theo")
    void followsChanges() {
        add("a.txt", "Quy định về xe công vụ.");
        assertThat(names(search.search(graph, "công vụ", 10))).containsExactly("a.txt");
        assertThatThrownBy(() -> add("a.txt", "Quy định mới.")).hasMessageContaining("Đã có tài liệu");
        documents.add(graph, "a.txt", "Quy định về nhà ở.".getBytes(StandardCharsets.UTF_8), true);
        assertThat(names(search.search(graph, "công vụ", 10))).isEmpty();
        assertThat(names(search.search(graph, "nhà ở", 10))).containsExactly("a.txt");
        assertThat(names(search.search(company.create(), "nhà ở", 10))).isEmpty();
        // Sửa thẳng trong SQL, như khi một máy chủ khác vừa ghi: lần tìm sau phải thấy.
        sql.sql("update document_chunk set content = 'Quy định về trang phục.' where document_id "
                        + "in (select id from document where graph_id = ?)")
                .param(graph.id())
                .update();
        sql.sql("update document set version = version + 1 where graph_id = ?")
                .param(graph.id())
                .update();
        assertThat(names(search.search(graph, "trang phục", 10))).containsExactly("a.txt");
        lifecycle.delete(graph);
        assertThat(sql.sql("select count(*) from document where graph_id = ?")
                        .param(graph.id())
                        .query(Long.class)
                        .single())
                .isZero();
        assertThat(sql.sql("select count(*) from document_chunk where document_id not in (select id from document)")
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    @DisplayName("Đọc được PDF, Word và file chữ; file khác hoặc hỏng thì báo rõ")
    void readsFiles() throws IOException {
        documents.add(graph, "bao-cao.pdf", pdf("Quarterly revenue report"), false);
        documents.add(graph, "hop-dong.docx", word("""
                <w:p><w:r><w:t>Hợp đồng </w:t></w:r><w:r><w:t>lao động</w:t></w:r></w:p><w:tbl><w:tr><w:tc><w:p><w:r><w:t>Họ tên</w:t></w:r></w:p></w:tc>
                <w:tc><w:p><w:r><w:t>Nguyễn Văn An</w:t></w:r></w:p></w:tc></w:tr></w:tbl><w:p><w:r><w:t>Điều 1</w:t><w:br/><w:t>Lương</w:t></w:r></w:p>"""), false);
        documents.add(graph, "utf16.txt", "\ufeffTiếng Việt có dấu".getBytes(StandardCharsets.UTF_16LE), false);
        // Dấu viết tách rời như trên máy Mac thì vẫn tìm ra bằng chữ gõ thường.
        documents.add(
                graph,
                "mac.txt",
                java.text.Normalizer.normalize("Kế toán trưởng", java.text.Normalizer.Form.NFD)
                        .getBytes(StandardCharsets.UTF_8),
                false);
        assertThat(names(search.search(graph, "quarterly revenue", 5))).containsExactly("bao-cao.pdf");
        assertThat(search.search(graph, "hợp đồng lao động", 5)
                        .found()
                        .getFirst()
                        .content())
                .isEqualTo("Hợp đồng lao động\nHọ tên | Nguyễn Văn An |\nĐiều 1\nLương");
        assertThat(names(search.search(graph, "tiếng Việt", 5))).containsExactly("utf16.txt");
        assertThat(names(search.search(graph, "kế toán", 5))).containsExactly("mac.txt");

        assertThatThrownBy(() -> documents.add(graph, "x", new byte[0], false)).hasMessageContaining("trống");
        assertThatThrownBy(() -> documents.add(graph, "x", pdf(""), false)).hasMessageContaining("không có chữ nào");
        assertThatThrownBy(() -> documents.add(graph, "x", "%PDF-1.7 hỏng".getBytes(StandardCharsets.UTF_8), false))
                .hasMessageContaining("PDF này");
        assertThatThrownBy(() -> documents.add(graph, "x", new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, 1, 2}, false))
                .hasMessageContaining("Chỉ đọc được");
        assertThatThrownBy(() ->
                        documents.add(graph, "x", new byte[] {(byte) 0xd0, (byte) 0xcf, 0x11, (byte) 0xe0}, false))
                .hasMessageContaining("(.doc)");
        assertThatThrownBy(() -> documents.add(graph, "x", word("<w:p><w:t>chưa đóng"), false))
                .hasMessageContaining("Word này");
        assertThatThrownBy(() -> documents.add(graph, "x", word("</w:body></w:document><!DOCTYPE x>"), false))
                .isInstanceOf(vn.graphplatform.shared.error.DomainException.class);
    }

    private static byte[] pdf(String text) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] word(String body) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
                            + body + "</w:body></w:document>")
                    .getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    @Test
    @DisplayName("Cắt đoạn: không đoạn nào quá dài, không mất chữ nào, hai đoạn liền nhau có chung vài câu")
    void splits() {
        String text = IntStream.range(0, 500)
                .mapToObj(i -> "Đây là câu thứ " + i + ".")
                .collect(Collectors.joining(" "));
        List<String> chunks = TextSplitter.split(text);
        assertThat(chunks).hasSizeGreaterThan(5).allMatch(chunk -> chunk.length() <= 1_200);
        for (int i = 0; i < 500; i++) {
            String sentence = "câu thứ " + i + ".";
            assertThat(chunks).anyMatch(chunk -> chunk.contains(sentence));
        }
        for (int i = 1; i < chunks.size(); i++) {
            String first = chunks.get(i).substring(0, chunks.get(i).indexOf('.') + 1);
            assertThat(chunks.get(i - 1)).contains(first);
        }
        assertThat(TextSplitter.split("x".repeat(3_000))).hasSize(3);
        assertThat(TextSplitter.split("một\n\n\n\n\nhai   ba")).containsExactly("một\n\nhai ba");
        assertThat(TextSplitter.split(" \n ")).isEmpty();
    }

    @Test
    @DisplayName("AI-1: chỉ người xem được cả đồ thị mới thấy tài liệu; chỉ người ghi được mọi loại mới thêm và xóa")
    void permissions() throws Exception {
        String url = "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + "/documents";
        Document document = add("mat.txt", "Danh sách lương thưởng.");
        people.limit("xem_mot_phan", "DEFAULT", graph.name(), "wx", "[\"người\"]", "[]");
        people.limit("xem_het", "DEFAULT", graph.name(), "x", null, null);
        for (String path : List.of("", "/search?query=x", "/" + document.id() + "/chunks")) {
            web.perform(get(url + path).with(people.as("xem_mot_phan"))).andExpect(status().isForbidden());
            web.perform(get(url + path).with(people.as("xem_het"))).andExpect(status().isOk());
        }
        for (String who : List.of("xem_mot_phan", "xem_het")) {
            web.perform(post(url + "?name=x.txt")
                            .with(people.as(who))
                            .contentType("application/octet-stream")
                            .content("x"))
                    .andExpect(status().isForbidden());
            web.perform(delete(url + "/" + document.id()).with(people.as(who))).andExpect(status().isForbidden());
        }
        web.perform(post(url + "?name=x.txt")
                        .with(people.as("admin"))
                        .contentType("application/octet-stream")
                        .content("Nội dung"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chunks").value(1));
        web.perform(delete(url + "/" + document.id()).with(people.as("admin"))).andExpect(status().isOk());
        web.perform(get(url).with(people.as("xem_het")))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("AI-5: chưa cho gửi nội dung dữ liệu thì tải tài liệu lên và tìm cũng không gửi gì ra ngoài")
    void sendsNothingUnlessAllowed() {
        settings.save(ModelPurpose.EMBEDDING, fake.form(Provider.OPENAI, true, false));
        add("a.txt", "Tài liệu nội bộ.");
        assertThat(search.search(graph, "nội bộ", 5).found()).hasSize(1);
        assertThat(tasks.last(graph, "document")).isEmpty();
        assertThat(fake.received).isEmpty();
    }
}
