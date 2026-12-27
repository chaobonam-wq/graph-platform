package vn.graphplatform.ingest.connector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.ingest.connector.HdfsSource.Config;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.shared.error.DomainException;

/** Một máy chủ giả nói đúng cách của WebHDFS: hỏi NameNode thì được chỉ sang DataNode. */
class HdfsSourceTest {
    private static final Format CSV = new Format(Format.Kind.CSV, null, null, true, true, null);

    private final Map<String, String> files = new TreeMap<>();
    private final List<String> asked = new ArrayList<>();
    private String dataNode = "127.0.0.1";
    private HttpServer server;
    private HdfsSource source;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/webhdfs/v1", this::nameNode);
        server.createContext(
                "/data",
                exchange -> answer(
                        exchange,
                        200,
                        files.get(exchange.getRequestURI().getPath().substring("/data".length()))));
        server.start();
        source = new HdfsSource(new AllowedHosts(Set.of("127.0.0.1")));
        files.put("/kho/năm 2026/b.csv", "a\n4\n5\n");
        files.put("/kho/năm 2026/a.csv", "a\n1\n2\n3\n");
        files.put("/kho/năm 2026/_SUCCESS", "");
        files.put("/kho/năm 2026/.tạm", "a\n9\n");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void nameNode(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath().substring("/webhdfs/v1".length());
        String query = exchange.getRequestURI().getQuery();
        asked.add(query);
        if (query.startsWith("op=LISTSTATUS")) {
            Map<String, String> found = files.entrySet().stream()
                    .filter(file -> file.getKey().equals(path) || file.getKey().startsWith(path + "/"))
                    .collect(Collectors.toMap(
                            file -> file.getKey().equals(path)
                                    ? ""
                                    : file.getKey().substring(path.length() + 1),
                            Map.Entry::getValue));
            if (found.isEmpty()) {
                answer(
                        exchange,
                        404,
                        "{\"RemoteException\":{\"exception\":\"FileNotFoundException\",\"message\":\"File " + path
                                + " does not exist.\"}}");
                return;
            }
            answer(
                    exchange,
                    200,
                    found.entrySet().stream()
                            .map(file -> "{\"pathSuffix\":\"%s\",\"type\":\"FILE\",\"length\":%d}"
                                    .formatted(file.getKey(), file.getValue().length()))
                            .collect(Collectors.joining(",", "{\"FileStatuses\":{\"FileStatus\":[", "]}}")));
            return;
        }
        String encoded = URLEncoder.encode(path, StandardCharsets.UTF_8)
                .replace("%2F", "/")
                .replace("+", "%20");
        exchange.getResponseHeaders()
                .add(
                        "Location",
                        "http://" + dataNode + ":" + server.getAddress().getPort() + "/data" + encoded);
        answer(exchange, 307, "");
    }

    private static void answer(HttpExchange exchange, int status, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private Config config(String path) {
        return new Config("127.0.0.1", server.getAddress().getPort(), false, "lan", path, CSV);
    }

    private RowReader open(String path, String from, String to) {
        return source.open("DEFAULT", config(path), null, new Part(from, to, false, "thử"));
    }

    private static List<Object> values(RowReader reader, int limit) {
        List<Object> values = new ArrayList<>();
        for (SourceRow sourceRow; values.size() < limit && (sourceRow = reader.next()) != null; ) {
            values.add(sourceRow.values().get("a"));
        }
        return values;
    }

    @Test
    @DisplayName("ING-2: đọc một file hoặc cả thư mục trên HDFS qua WebHDFS, bỏ qua file ẩn và file báo hiệu")
    void reads() {
        try (RowReader one = open("/kho/năm 2026/b.csv", null, null)) {
            assertThat(one.next().place()).isEqualTo("2");
            assertThat(values(one, 10)).containsExactly("5");
        }
        try (RowReader all = open("/kho/năm 2026", null, null)) {
            assertThat(all.columns()).containsExactly("a");
            assertThat(all.next().place()).isEqualTo("/kho/năm 2026/a.csv:2");
            assertThat(values(all, 10)).containsExactly("2", "3", "4", "5");
            assertThat(all.next()).isNull();
        }
        assertThat(asked).allMatch(query -> query.endsWith("user.name=lan"));
    }

    @Test
    @DisplayName("ING-4: dừng ở giữa thư mục thì đọc tiếp đúng chỗ; file thêm sau "
            + "có tên đứng sau thì được đọc ở lần kế tiếp")
    void resumes() {
        List<Object> all = new ArrayList<>();
        String position = null;
        for (int i = 0; i < 5; i++) {
            try (RowReader reader = open("/kho/năm 2026", position, null)) {
                all.addAll(values(reader, 1));
                position = reader.position();
            }
        }
        assertThat(all).containsExactly("1", "2", "3", "4", "5");
        assertThat(position).isEqualTo("2 /kho/năm 2026/b.csv");
        files.put("/kho/năm 2026/c.csv", "a\n6\n7\n");
        try (RowReader reader = open("/kho/năm 2026", position, "1 /kho/năm 2026/c.csv")) {
            assertThat(values(reader, 10)).containsExactly("6");
        }
    }

    @Test
    @DisplayName("ING-6: chỉ nối tới máy được phép, kể cả khi HDFS chỉ sang máy khác; HDFS từ chối thì nói rõ lý do")
    void refuses() {
        assertThatThrownBy(() -> open("/không/có", null, null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("HDFS từ chối (404): File /không/có does not exist.");
        dataNode = "localhost";
        assertThatThrownBy(() -> open("/kho/năm 2026/a.csv", null, null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("chưa được phép nối tới localhost");
        assertThatThrownBy(() -> source.validate("DEFAULT", new Config("10.0.0.9", 9870, false, null, "/a", CSV)))
                .hasMessageContaining("10.0.0.9:9870");
        assertThatThrownBy(() -> source.validate("DEFAULT", new Config("127.0.0.1", 9870, false, null, "a", CSV)))
                .hasMessageContaining("bắt đầu bằng dấu /");
        assertThatThrownBy(() -> source.validate("DEFAULT", new Config("127.0.0.1/x?", 9870, false, null, "/a", CSV)))
                .hasMessageContaining("không hợp lệ");
        Config closed = new Config("127.0.0.1", 1, false, null, "/a", CSV);
        assertThatThrownBy(() -> source.open("DEFAULT", closed, null, Part.all("thử")))
                .hasMessageContaining("Không nối được tới HDFS");
    }
}
