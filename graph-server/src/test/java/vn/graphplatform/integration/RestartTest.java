package vn.graphplatform.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import vn.graphplatform.GraphPlatformApplication;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.task.api.BackgroundTasks;

/** Tắt rồi mở lại cả ứng dụng, với dữ liệu nằm trên đĩa. */
class RestartTest {
    private static final int PEOPLE = 6000;

    @TempDir
    Path folder;

    private void run(Consumer<ConfigurableApplicationContext> work, String... more) {
        String server = System.getenv("GRAPH_TEST_DB_URL");
        String database = server != null
                ? server.replaceFirst(
                        "currentSchema=.*",
                        "currentSchema=r" + Math.abs(folder.toString().hashCode()))
                : "jdbc:h2:file:" + folder.resolve("sql").toString().replace('\\', '/')
                        + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE";
        try (ConfigurableApplicationContext app = new SpringApplicationBuilder(GraphPlatformApplication.class)
                .profiles("test")
                .run(Stream.concat(
                                Stream.of(
                                        "--server.port=0",
                                        "--spring.datasource.url=" + database,
                                        "--graph.store.directory=" + folder.resolve("graphs")),
                                Stream.of(more))
                        .toArray(String[]::new))) {
            CurrentUser.asSystem(() -> {
                work.accept(app);
                return null;
            });
        }
    }

    @Test
    @DisplayName("TSK-3: tắt giữa lúc đang dựng chỉ mục, mở lại thì chỉ mục vẫn dựng xong và đúng")
    void indexBuildSurvivesRestart() {
        run(app -> {
            Graph graph = app.getBean(GraphLifecycle.class).create("DEFAULT", "ben", null, null);
            SchemaCatalog schemas = app.getBean(SchemaCatalog.class);
            schemas.run(graph, """
                    schema.propertyKey('tên').create();
                    schema.propertyKey('tuổi').asInt().create();
                    schema.vertexLabel('người').properties('tên', 'tuổi').primaryKeys('tên').create();
                    """);
            app.getBean(GraphDataService.class).write(graph, editor -> {
                for (int i = 0; i < PEOPLE; i++) {
                    editor.addVertex("người", null, Map.of("tên", "p" + i, "tuổi", i % 100));
                }
                return null;
            });
            schemas.run(graph, "schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create()");
            // Tắt ngay: tác vụ vừa vào hàng đợi hoặc mới chạy được một phần.
        });
        run(app -> {
            GraphCatalog graphs = app.getBean(GraphCatalog.class);
            GraphLifecycle lifecycle = app.getBean(GraphLifecycle.class);
            Graph graph = graphs.get("DEFAULT", "ben");
            long deadline = System.nanoTime() + 60_000_000_000L;
            while (app.getBean(BackgroundTasks.class).busy(graph)) {
                assertThat(System.nanoTime()).isLessThan(deadline);
                Thread.onSpinWait();
            }
            assertThat(app.getBean(SchemaCatalog.class)
                            .of(graphs.get("DEFAULT", "ben"))
                            .vertexLabel("người")
                            .propertyIndexes())
                    .singleElement()
                    .extracting(index -> index.status())
                    .isEqualTo(Status.CREATED);
            GraphDataService data = app.getBean(GraphDataService.class);
            assertThat(data.<Long>read(
                            graph,
                            view -> view.vertices(Search.label("người", new Condition("tuổi", Operator.LT, 10)))
                                    .count()))
                    .isEqualTo(PEOPLE / 10);
            lifecycle.delete(graph);
        });
    }

    @Test
    @DisplayName("QRY-6: máy chủ chết đúng lúc một câu nền đang ghi thì mở lại không tự "
            + "chạy câu đó lần nữa; đang đọc thì chạy lại")
    void interruptedWriteIsNotRepeated() {
        long[] ids = new long[2];
        run(app -> {
            Graph graph = app.getBean(GraphLifecycle.class).create("DEFAULT", "ghi", null, null);
            app.getBean(SchemaCatalog.class).run(graph, "schema.vertexLabel('nút').useAutomaticId().create()");
            JdbcClient sql = app.getBean(JdbcClient.class);
            for (int i = 0; i < 2; i++) {
                String content = i == 0 ? "g.addV('nút')" : "g.V().count()";
                sql.sql("insert into query_history (graph_id, username, language, content, "
                                + "status, duration, created_at) "
                                + "values (?, 'admin', 'GREMLIN', ?, ?, 0, current_timestamp)")
                        .param(graph.id())
                        .param(content)
                        .param(i == 0 ? "WRITING" : "RUNNING")
                        .update();
                long history = sql.sql("select max(id) from query_history")
                        .query(Long.class)
                        .single();
                sql.sql("insert into task (graph_id, type, name, status, progress, input, system, "
                                + "creator, created_at, updated_at) "
                                + "values (?, 'gremlin', 'câu', 'RUNNING', 0, ?, false, 'admin', "
                                + "current_timestamp, current_timestamp)")
                        .param(graph.id())
                        .param("{\"history\": " + history + ", \"content\": \"" + content + "\"}")
                        .update();
                ids[i] = sql.sql("select max(id) from task").query(Long.class).single();
            }
        });
        run(app -> {
            Graph graph = app.getBean(GraphCatalog.class).get("DEFAULT", "ghi");
            BackgroundTasks tasks = app.getBean(BackgroundTasks.class);
            long deadline = System.nanoTime() + 20_000_000_000L;
            while (!tasks.get(graph, ids[0]).status().finished()
                    || !tasks.get(graph, ids[1]).status().finished()) {
                assertThat(System.nanoTime()).isLessThan(deadline);
                Thread.onSpinWait();
            }
            assertThat(tasks.get(graph, ids[0]).result()).contains("không tự chạy lại");
            assertThat(tasks.get(graph, ids[1]).result()).contains("\"data\":[0]");
            assertThat(app.getBean(JdbcClient.class)
                            .sql("select status from query_history order by id")
                            .query(String.class)
                            .list())
                    .containsExactly("FAILED", "SUCCESS");
        });
    }

    private static HttpResponse<String> login(ConfigurableApplicationContext app, String password, String cookie) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"
                        + app.getEnvironment().getRequiredProperty("local.server.port") + "/api/v1.3/auth/login"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"user_name\": \"admin\", \"user_password\": \"" + password + "\"}"));
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(request.build(), BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    @DisplayName("AUT-1, AUT-2, AUT-3: lần đầu sinh mật khẩu quản trị và chỉ in một lần; chỉ lưu bản băm; đăng "
            + "nhập xong thì đổi mã phiên")
    void firstStart(CapturedOutput output) {
        Pattern printed = Pattern.compile("tài khoản admin, mật khẩu: (\\S+)");
        String[] password = new String[1];
        run(
                app -> {
                    assertThat(printed.matcher(output).results()).hasSize(1);
                    password[0] = printed.matcher(output)
                            .results()
                            .findFirst()
                            .orElseThrow()
                            .group(1);
                    assertThat(app.getBean(JdbcClient.class)
                                    .sql("select password from account where username = 'admin'")
                                    .query(String.class)
                                    .single())
                            .startsWith("{bcrypt}")
                            .doesNotContain(password[0]);
                    assertThat(login(app, "sai", null).statusCode()).isEqualTo(401);
                    String first = login(app, password[0], null)
                            .headers()
                            .firstValue("Set-Cookie")
                            .orElseThrow();
                    assertThat(first).startsWith("GRAPH_SESSION=").contains("HttpOnly", "SameSite=Strict");
                    String old = first.split(";", 2)[0];
                    assertThat(login(app, password[0], old)
                                    .headers()
                                    .firstValue("Set-Cookie")
                                    .orElseThrow())
                            .startsWith("GRAPH_SESSION=")
                            .doesNotStartWith(old);
                },
                "--graph.admin-password=");
        run(
                app -> {
                    assertThat(printed.matcher(output).results()).hasSize(1);
                    assertThat(login(app, password[0], null).statusCode()).isEqualTo(200);
                },
                "--graph.admin-password=");
    }

    @Test
    @DisplayName("GRA-9: kho bỏ đi mà chưa kịp xóa thì lần chạy sau xóa tiếp")
    void unusedStoreIsRemovedLater() {
        String[] store = new String[1];
        run(app -> {
            Graph graph = app.getBean(GraphLifecycle.class).create("DEFAULT", "rac", null, null);
            app.getBean(GraphDataService.class).read(graph, view -> null);
            store[0] = graph.store();
            app.getBean(JdbcClient.class).sql("delete from graph").update();
        });
        assertThat(folder.resolve("graphs").resolve(store[0])).exists();
        run(app -> {
            app.getBean(JdbcClient.class)
                    .sql("insert into unused_store (store) values (?)")
                    .param(store[0])
                    .update();
            long deadline = System.nanoTime() + 20_000_000_000L;
            while (Files.exists(folder.resolve("graphs").resolve(store[0]))) {
                assertThat(System.nanoTime()).isLessThan(deadline);
                Thread.onSpinWait();
            }
        });
    }
}
