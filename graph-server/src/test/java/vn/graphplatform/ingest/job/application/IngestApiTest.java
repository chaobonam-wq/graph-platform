package vn.graphplatform.ingest.job.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.datasource.persistence.DatasourceRepository;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.shared.security.Secrets;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;
import vn.graphplatform.support.Trouble;

/** Nguồn dữ liệu và việc nhập, đi từ ngoài vào. */
@AppTest
class IngestApiTest {
    private static final String SPACE = "/api/v1.3/graphspaces/DEFAULT";
    private static final String PEOPLE =
            "{\"vertices\":[{\"label\":\"người\",\"fields\":{\"mã\":\"mã\",\"tuổi\":\"tuổi\"}}]}";

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    Sheets sheets;

    @Autowired
    ImportScheduler plans;

    @Autowired
    ImportJobRepository jobs;

    @Autowired
    DatasourceRepository sources;

    @Autowired
    Secrets secrets;

    @Autowired
    JdbcClient sql;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    Trouble trouble;

    private Graph graph;
    private String g;

    @BeforeEach
    void create() {
        people.add("quan.tri", "DEFAULT", null);
        people.add("nguoi.sua", "DEFAULT", "Người sửa");
        people.add("ban.sua", "DEFAULT", "Người sửa");
        people.add("nguoi.xem", "DEFAULT", "Người xem");
        graph = sheets.graph();
        g = SPACE + "/graphs/" + graph.name();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String name) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(name)));
    }

    private static <T> T read(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private ResultActions upload(String file, String text, String name) throws Exception {
        return web.perform(post(SPACE + "/datasources/files")
                .param("name", file)
                .contentType("application/octet-stream")
                .content(text.getBytes(StandardCharsets.UTF_8))
                .with(people.as(name)));
    }

    /** Tải file lên rồi tạo nguồn, trả về số hiệu nguồn. */
    private int source(String text, String name) throws Exception {
        String file = read(upload("người.csv", text, name).andExpect(status().isOk()), "$.data.file");
        return read(
                send(post(SPACE + "/datasources"), """
                {"name":"%s","type":"FILE","config":{"file":"%s","file_name":"người.csv","format":{"kind":"CSV","delimiter":",","quotes":true,"header":true}}}""".formatted(Sheets.name(), file), name)
                        .andExpect(status().isOk()),
                "$.data.id");
    }

    private String job(int source, String more) {
        return "{\"name\":\"%s\",\"datasource_id\":%d,\"mapping\":%s%s}".formatted(Sheets.name(), source, PEOPLE, more);
    }

    @Test
    @DisplayName(
            "ING-2, ING-3: tải file, xem thử, khai báo ánh xạ, chạy, xem và tải các dòng hỏng, xuất ra rồi nhập lại")
    void importsAFile() throws Exception {
        ResultActions uploaded = upload("người.csv", "\uFEFFmã;tuổi\nAn;30\nBình;già\n", "nguoi.sua");
        uploaded.andExpect(jsonPath("$.data.format.kind").value("CSV"))
                .andExpect(jsonPath("$.data.format.delimiter").value(";"));
        String form = "{\"name\":\"%s\",\"type\":\"FILE\",\"config\":{\"file\":\"%s\",\"format\":%s}}"
                .formatted(
                        Sheets.name(),
                        read(uploaded, "$.data.file"),
                        "{\"kind\":\"CSV\",\"delimiter\":\";\",\"quotes\":true,\"header\":true}");
        send(post(SPACE + "/datasources/preview"), form, "nguoi.sua")
                .andExpect(jsonPath("$.data.columns[1]").value("tuổi"))
                .andExpect(jsonPath("$.data.rows[1].cells.tuổi").value("già"));
        send(post(SPACE + "/datasources/preview?rows=1"), form, "nguoi.sua")
                .andExpect(jsonPath("$.data.rows.length()").value(1));
        send(post(SPACE + "/datasources/preview?rows=501"), form, "nguoi.sua").andExpect(status().isBadRequest());
        upload("người.xlsx", "PK\u0003\u0004 đã đứt", "nguoi.sua")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("bị hỏng")));
        upload("ảnh.png", "PNG\u0000\u0001", "nguoi.sua")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("không phải một bảng dữ liệu")));
        upload("giấy.csv", "%PDF-1.7", "nguoi.sua").andExpect(status().isBadRequest());
        int source =
                read(send(post(SPACE + "/datasources"), form, "nguoi.sua").andExpect(status().isOk()), "$.data.id");
        send(post(SPACE + "/datasources"), form.replace("\"name\":\"n", "\"name\":\"m"), "nguoi.sua")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("đã thuộc về một nguồn khác")));

        ResultActions created =
                send(post(g + "/imports"), job(source, ""), "nguoi.sua").andExpect(status().isOk());
        int job = read(created, "$.data.id");
        int run = read(
                send(post(g + "/imports/" + job + "/run"), "{}", "nguoi.sua").andExpect(status().isOk()), "$.data.id");
        assertThat(sheets.await(run).status()).isEqualTo(Status.SUCCESS);
        send(get(g + "/imports"), null, "nguoi.sua")
                .andExpect(jsonPath("$.data.records[0].last_run.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.records[0].last_run.rows_failed").value(1))
                .andExpect(jsonPath("$.data.records[0].datasource_type").value("FILE"));
        send(get(g + "/imports/" + job + "/runs"), null, "nguoi.sua")
                .andExpect(jsonPath("$.data.records[0].vertices").value(1));
        send(get(g + "/imports/" + job + "/runs/" + run + "/errors"), null, "nguoi.sua")
                .andExpect(jsonPath("$.data[0].cells['mã']").value("Bình"))
                .andExpect(jsonPath("$.data[0].cells['~lỗi']")
                        .value(containsString("phải là số nguyên không quá 2,1 tỷ (INT)")));
        assertThat(download(g + "/imports/" + job + "/runs/" + run + "/errors/file"))
                .isEqualTo("\uFEFF~dòng,~lỗi,mã,tuổi\r\n3,\"'tuổi' phải là số nguyên không quá 2,1 tỷ (INT), "
                        + "nhưng nhận được 'già'\",Bình,già\r\n");

        String exported = download(g + "/export?label=người");
        assertThat(exported).isEqualTo("\uFEFF~id,mã,tuổi,tiền,ngày,thẻ\r\n1:An,An,30,,,\r\n");
        // Mỗi lần gọi qua web xong thì luồng này không còn mang danh ai.
        CurrentUser.asSystem(() -> {
            Graph copy = sheets.graph();
            assertThat(sheets.succeed(copy, sheets.job(copy, sheets.csv(exported), PEOPLE))
                            .vertices())
                    .isEqualTo(1);
            assertThat(sheets.people(copy, "tuổi")).isEqualTo(Map.of("An", 30));
            return null;
        });

        send(delete(SPACE + "/datasources/" + source), null, "nguoi.sua").andExpect(status().isConflict());
        send(delete(g + "/imports/" + job), null, "nguoi.sua").andExpect(status().isOk());
        assertThat(sheets.errors.of(run)).doesNotExist();
        String file = JsonPath.read(form, "$.config.file");
        assertThat(sheets.uploadStorage.file(file)).exists();
        send(delete(SPACE + "/datasources/" + source), null, "nguoi.sua").andExpect(status().isOk());
        assertThatFileIsGone(file);
    }

    private void assertThatFileIsGone(String file) {
        assertThatThrownBy(() -> sheets.uploadStorage.file(file)).hasMessageContaining("không còn");
    }

    private String download(String url) throws Exception {
        ResultActions started = send(get(url), null, "nguoi.sua").andExpect(status().isOk());
        return web.perform(asyncDispatch(started.andReturn()))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("ING-5: mật khẩu được mã hóa khi lưu, không bao giờ trả ra; đổi địa chỉ thì phải nhập lại")
    void passwords() throws Exception {
        String config =
                "{\"kind\":\"POSTGRESQL\",\"host\":\"localhost\",\"port\":5999,\"database\":\"kho\",\"username\":\"doc\",\"table\":\"t\"}";
        String form = "{\"name\":\"%s\",\"type\":\"DATABASE\",\"config\":%s,\"password\":%s}";
        String name = Sheets.name();
        send(post(SPACE + "/datasources"), form.formatted(name, config, "\"bi-mat\""), "nguoi.sua")
                .andExpect(status().isForbidden());
        ResultActions created = send(
                        post(SPACE + "/datasources"), form.formatted(name, config, "\"bi-mat\""), "quan.tri")
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("bi-mat"))))
                .andExpect(jsonPath("$.data.has_password").value(true));
        int id = read(created, "$.data.id");
        String stored = sources.findById((long) id).orElseThrow().secret();
        assertThat(stored).isNotNull().doesNotContain("bi-mat");
        assertThat(secrets.open(stored)).isEqualTo("bi-mat");
        assertThat(secrets.lock("bi-mat"))
                .as("mã hóa hai lần ra hai chuỗi khác nhau")
                .isNotEqualTo(stored);
        assertThat(sql.sql("select config from datasource where id = ?")
                        .param(id)
                        .query(String.class)
                        .single())
                .doesNotContain("bi-mat");

        String url = SPACE + "/datasources/" + id;
        send(put(url), form.formatted(name, config.replace("\"t\"", "\"t2\""), "null"), "quan.tri")
                .andExpect(jsonPath("$.data.has_password").value(true));
        send(put(url), form.formatted(name, config.replace("5999", "6000"), "null"), "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("nhập lại mật khẩu")));
        send(
                        post(SPACE + "/datasources/preview?id=" + id),
                        form.formatted(name, config.replace("5999", "6000"), "null"),
                        "quan.tri")
                .andExpect(status().isBadRequest());
        // Người không sửa được nguồn thì dùng được, nhưng không thấy địa chỉ và tên đăng nhập.
        send(get(SPACE + "/datasources?page_size=-1"), null, "nguoi.sua")
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("5999"))))
                .andExpect(jsonPath("$.data.records[?(@.id == " + id + ")].editable")
                        .value(false));
        send(put(url), form.formatted(name, config, "\"\""), "quan.tri")
                .andExpect(jsonPath("$.data.has_password").value(false));
    }

    @Test
    @DisplayName("ING-12: chưa khai báo Kafka thì không bật gửi thay đổi được, và màn hình biết vì sao")
    void noKafka() throws Exception {
        String changes = g + "/changes";
        send(get(changes), null, "quan.tri")
                .andExpect(jsonPath("$.data.ready").value(false))
                .andExpect(jsonPath("$.data.changes").value("OFF"));
        send(put(changes), "{\"changes\": \"IDS\"}", "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("GRAPH_KAFKA_SERVERS")));
    }

    @Test
    @DisplayName("ING-6: chỉ đọc file trong thư mục tải lên, chỉ nối tới máy được phép")
    void guards() throws Exception {
        for (String file :
                List.of("../../data/secret.key", "C:/Windows/win.ini", "x", "00000000-0000-0000-0000-000000000000")) {
            String form =
                    "{\"name\":\"x\",\"type\":\"FILE\",\"config\":{\"file\":\"%s\",\"format\":{\"kind\":\"CSV\"}}}"
                            .formatted(file);
            send(post(SPACE + "/datasources/preview"), form, "nguoi.sua").andExpect(status().is4xxClientError());
        }
        String database =
                "{\"name\":\"x\",\"type\":\"DATABASE\",\"config\":{\"kind\":\"POSTGRESQL\",\"host\":\"%s\",\"port\":5432,\"database\":\"%s\",%s}}";
        for (String wrong : List.of(
                database.formatted("169.254.169.254", "a", "\"table\":\"t\""),
                database.formatted("localhost", "a?socketFactory=x", "\"table\":\"t\""),
                database.formatted("localhost/x", "a", "\"table\":\"t\""),
                database.formatted("localhost", "a", "\"query\":\"delete from t\""),
                database.formatted("localhost", "a", "\"query\":\"select 1; drop table t\""),
                database.formatted("localhost", "a", "\"table\":\"t\",\"query\":\"select 1\""))) {
            send(post(SPACE + "/datasources/preview"), wrong, "quan.tri").andExpect(status().isBadRequest());
        }
        upload("x.csv", "", "nguoi.sua").andExpect(status().isBadRequest());
        upload("x.csv", "a", "nguoi.xem").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ING-7: ai ghi được đồ thị thì nhập được; việc của người khác thì không "
            + "sửa được; không ghi quá quyền của mình")
    void permissions() throws Exception {
        int source = source("mã,tuổi\na,1\n", "nguoi.sua");
        int job = read(send(post(g + "/imports"), job(source, ""), "nguoi.sua"), "$.data.id");
        for (String url : List.of(g + "/imports", g + "/imports/" + job, SPACE + "/datasources")) {
            send(get(url), null, "nguoi.xem").andExpect(status().isForbidden());
        }
        send(post(g + "/imports/" + job + "/run"), "{}", "nguoi.xem").andExpect(status().isForbidden());
        send(delete(SPACE + "/datasources/" + source), null, "ban.sua").andExpect(status().isForbidden());

        // Chỉ được ghi một loại thì việc nhập loại khác dừng ngay, không phải mỗi dòng một lỗi.
        people.limit("mot.loai", "DEFAULT", graph.name(), "wx", "[\"ngân hàng\"]", null);
        send(put(g + "/imports/" + job), job(source, ""), "mot.loai").andExpect(status().isForbidden());
        // Loại không được xem thì coi như không có; được xem mà không được ghi thì nói rõ.
        for (String message : List.of("Chưa khai báo loại đỉnh 'người'", "không có quyền ghi dữ liệu loại 'người'")) {
            int run = read(
                    send(post(g + "/imports/" + job + "/run"), "{}", "mot.loai").andExpect(status().isOk()),
                    "$.data.id");
            ImportRun failed = sheets.await(run);
            assertThat(failed.status()).isEqualTo(Status.FAILED);
            assertThat(failed.message()).contains(message);
            assertThat(failed.rowsFailed()).isZero();
            if (message.startsWith("Chưa")) {
                people.also("mot.loai", "DEFAULT", "Người xem");
            }
        }
    }

    @Test
    @DisplayName("ING-8: chạy theo lịch với quyền của người lưu, máy chủ tắt lâu cũng chỉ chạy bù một lần; "
            + "người đó mất quyền thì lịch không ghi được")
    void schedules() throws Exception {
        int source = source("mã,tuổi\na,1\n", "nguoi.sua");
        send(post(g + "/imports"), job(source, ",\"schedule\":\"CRON\",\"cron\":\"sai\",\"enabled\":true"), "nguoi.sua")
                .andExpect(status().isBadRequest());
        send(post(g + "/imports"), job(source, ",\"schedule\":\"LIVE\""), "nguoi.sua")
                .andExpect(status().isBadRequest());
        int id = read(
                send(
                                post(g + "/imports"),
                                job(source, ",\"schedule\":\"CRON\",\"cron\":\"0 0 2 * * *\",\"enabled\":true"),
                                "nguoi.sua")
                        .andExpect(status().isOk()),
                "$.data.id");
        ImportJob job = jobs.findById((long) id).orElseThrow();
        assertThat(job.nextAt().getHour()).isEqualTo(2);
        LocalDateTime later = LocalDateTime.now().plusDays(9);
        plans.run(later);
        plans.run(later);
        assertThat(sheets.running.list(job)).hasSize(1);
        ImportRun run = sheets.await(sheets.running.list(job).getFirst().id());
        assertThat(run.creator()).isEqualTo("nguoi.sua");
        assertThat(run.status()).isEqualTo(Status.SUCCESS);
        assertThat(jobs.findById(job.id()).orElseThrow().nextAt()).isAfter(later);

        people.limit("nguoi.sua", "DEFAULT", graph.name(), "x", null, null);
        plans.run(later.plusDays(3));
        ImportRun refused = sheets.await(sheets.running.list(job).getFirst().id());
        assertThat(refused.status()).isEqualTo(Status.FAILED);

        events.publishEvent(new AccountDeleted("nguoi.sua"));
        assertThat(jobs.findById(job.id()).orElseThrow()).satisfies(now -> {
            assertThat(now.enabled()).isFalse();
            assertThat(now.creator()).isEqualTo("(đã xóa)");
        });
    }

    private ImportJob now(ImportJob job) {
        return jobs.findById(job.id()).orElseThrow();
    }

    private void set(ImportJob job, String change) {
        sql.sql("update import_job set " + change + " where id = ?")
                .param(job.id())
                .update();
    }

    @Test
    @DisplayName("CHU-14, ING-7: việc nhập vừa bị người khác sửa hoặc xóa thì chạy, dừng, sửa, xóa đều theo bản "
            + "mới nhất, không theo bản đọc trước đó")
    void followsTheLatestDeclaration() throws Exception {
        // Ghi được nhưng không xóa được dữ liệu, nên chỉ sửa được việc nhập của chính mình.
        people.limit("chu.cu", "DEFAULT", graph.name(), "wx", null, null);
        Datasource source = CurrentUser.as("chu.cu", () -> sheets.csv("mã,tuổi\na,1\n"));
        ImportJob job = CurrentUser.as("chu.cu", () -> sheets.job(graph, source, PEOPLE));
        String url = g + "/imports/" + job.id();
        set(job, "schedule = 'LIVE'");
        ResultActions started = trouble.meanwhile(
                () -> set(job, "schedule = 'MANUAL'"), () -> send(post(url + "/run"), "{}", "chu.cu"));
        started.andExpect(status().isOk()).andExpect(jsonPath("$.data.task_id").isNumber());
        assertThat(now(job).enabled()).isFalse();
        int run = read(started, "$.data.id");
        assertThat(sheets.await(run).status()).isEqualTo(Status.SUCCESS);

        // Vừa có người lưu lại nên việc này là của họ, chủ cũ không đụng vào được nữa.
        String form = job(source.id().intValue(), "");
        for (Callable<ResultActions> late : List.<Callable<ResultActions>>of(
                () -> send(put(url), form, "chu.cu"), () -> send(delete(url), null, "chu.cu"))) {
            trouble.meanwhile(() -> set(job, "creator = 'ban.sua'"), late).andExpect(status().isForbidden());
            set(job, "creator = 'chu.cu'");
        }
        set(job, "schedule = 'LIVE', enabled = true");
        LocalDateTime time = LocalDateTime.now();
        ImportRun live = sheets.runs.save(
                new ImportRun(null, job.id(), Status.RUNNING, null, 0, 0, 0, 0, 0, null, "chu.cu", time, time));
        trouble.meanwhile(() -> set(job, "creator = 'ban.sua'"), () -> send(post(url + "/stop"), null, "chu.cu"))
                .andExpect(status().isForbidden());
        assertThat(sheets.runs.findById(live.id()).orElseThrow().status()).isEqualTo(Status.RUNNING);

        trouble.meanwhile(() -> jobs.deleteById(job.id()), () -> send(post(url + "/run"), "{}", "ban.sua"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CHU-15, ING-8: máy chủ sập giữa lúc hẹn lần sau và tạo tác vụ thì không mất lần chạy đó; lần "
            + "trước chưa xong thì bỏ qua, chờ lần hẹn kế")
    void schedulesSurviveCrashes() {
        ImportJob job = CurrentUser.as(
                "nguoi.sua", () -> sheets.job(graph, sheets.csv("mã,tuổi\na,1\n"), PEOPLE, false, Schedule.CRON));
        LocalDateTime later = LocalDateTime.now().plusDays(9);
        trouble.crashNextTask();
        plans.run(later);
        assertThat(sheets.running.list(job)).isEmpty();
        assertThat(now(job).nextAt()).isEqualTo(job.nextAt());
        plans.run(later);
        assertThat(sheets.running.list(job)).hasSize(1);
        assertThat(sheets.await(sheets.running.list(job).getFirst().id()).status())
                .isEqualTo(Status.SUCCESS);

        LocalDateTime busy = later.plusDays(3);
        sheets.runs.save(
                new ImportRun(null, job.id(), Status.RUNNING, null, 0, 0, 0, 0, 0, null, "nguoi.sua", later, later));
        plans.run(busy);
        assertThat(sheets.running.list(job)).hasSize(2);
        assertThat(now(job).nextAt()).isAfter(busy);
    }

    @Test
    @DisplayName("ING-9: dừng việc đang chạy từ trang nhập hay trang tác vụ đều được; "
            + "xóa đồ thị thì việc nhập và file lỗi cũng hết")
    void stopsAndCleansUp() throws Exception {
        StringBuilder text = new StringBuilder("mã,tuổi\nhỏng,x\n");
        for (int i = 0; i < 300_000; i++) {
            text.append("p").append(i).append(",1\n");
        }
        Datasource source = CurrentUser.as("nguoi.sua", () -> sheets.csv(text.toString()));
        for (boolean byTask : new boolean[] {false, true}) {
            ImportJob job =
                    CurrentUser.as("nguoi.sua", () -> sheets.job(graph, source, PEOPLE, false, Schedule.MANUAL));
            ResultActions started = send(post(g + "/imports/" + job.id() + "/run"), "{}", "nguoi.sua")
                    .andExpect(status().isOk());
            int run = read(started, "$.data.id");
            int task = read(started, "$.data.task_id");
            send(delete(g + "/imports/" + job.id()), null, "nguoi.sua").andExpect(status().isConflict());
            while (sheets.runs.findById((long) run).orElseThrow().rowsRead() == 0) {
                Sheets.sleep(10);
            }
            String stop = byTask ? g + "/async-tasks/cancel/" + task : g + "/imports/" + job.id() + "/stop";
            send(post(stop), null, "nguoi.sua").andExpect(status().isOk());
            ImportRun stopped = sheets.await(run);
            assertThat(stopped.status()).isEqualTo(Status.STOPPED);
            // Dừng rồi chạy tiếp thì làm nốt phần còn lại.
            if (byTask) {
                continue;
            }
            assertThat(CurrentUser.as("nguoi.sua", () -> sheets.run(graph, job, true))
                            .rowsRead())
                    .isEqualTo(300_001);
            assertThat(Files.exists(sheets.errors.of(run))).isTrue();
        }
        List<Long> runs = jobs.findByGraphIdOrderByIdDesc(graph.id()).stream()
                .flatMap(job -> sheets.running.list(job).stream())
                .map(ImportRun::id)
                .toList();
        assertThat(runs).hasSize(2);
        CurrentUser.asSystem(() -> {
            sheets.lifecycle.delete(graph);
            return null;
        });
        assertThat(jobs.findByGraphIdOrderByIdDesc(graph.id())).isEmpty();
        assertThat(runs).noneMatch(run -> Files.exists(sheets.errors.of(run)));
    }
}
