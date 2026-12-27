package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;

/**
 * File hoặc cả thư mục trên HDFS, đọc qua WebHDFS, là cách đọc bằng HTTP có sẵn trong Hadoop. Chưa hỗ trợ Kerberos.
 */
@Component
class HdfsSource implements Source<HdfsSource.Config> {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /**
     * @param port cổng HTTP của NameNode, thường là 9870
     * @param username đọc với tư cách người này
     * @param path đường dẫn tới file hoặc thư mục
     */
    record Config(String host, int port, boolean tls, String username, String path, Format format) {}

    /** @param path đường dẫn đầy đủ */
    private record Item(String path, long size) {}

    private final AllowedHosts hosts;
    // Không tự đi theo chỗ chuyển hướng: phải xem địa chỉ mới có được phép không đã.
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    HdfsSource(AllowedHosts hosts) {
        this.hosts = hosts;
    }

    @Override
    public Type type() {
        return Type.HDFS;
    }

    @Override
    public Class<Config> config() {
        return Config.class;
    }

    @Override
    public void validate(String space, Config config) {
        hosts.require(config.host(), config.port());
        check(config.path() != null && config.path().startsWith("/"), "Đường dẫn trên HDFS phải bắt đầu bằng dấu /");
        check(config.format() != null, "Chưa chọn định dạng của file");
        config.format().validate();
    }

    @Override
    public RowReader open(String space, Config config, String password, Part part) {
        return new Reader(config, part);
    }

    /** Các file cần đọc, xếp theo tên. File ẩn và file báo hiệu của Hadoop như {@code _SUCCESS} thì bỏ qua. */
    private List<Item> files(Config config) {
        HttpResponse<InputStream> response = send(url(config, config.path(), "LISTSTATUS"));
        try (InputStream in = response.body()) {
            JsonNode list = JSON.readTree(in).path("FileStatuses").path("FileStatus");
            List<Item> files = list.valueStream()
                    .filter(item -> item.path("type").asString().equals("FILE"))
                    .map(item -> new Item(
                            join(config.path(), item.path("pathSuffix").asString()),
                            item.path("length").asLong()))
                    .filter(item -> !item.path.matches(".*/[._][^/]*"))
                    .sorted(Comparator.comparing(Item::path))
                    .toList();
            check(!files.isEmpty(), "Thư mục %s trên HDFS không có file nào", config.path());
            return files;
        } catch (IOException | JacksonException e) {
            throw unreachable("%s:%d không trả lời đúng kiểu WebHDFS", config.host(), config.port());
        }
    }

    private InputStream open(Config config, String path) {
        URI at = url(config, path, "OPEN");
        // NameNode chỉ đường sang DataNode đang giữ nội dung file.
        for (int i = 0; i < 5; i++) {
            HttpResponse<InputStream> response = send(at);
            if (response.statusCode() < 300) {
                return response.body();
            }
            close(response.body());
            at = at.resolve(response.headers()
                    .firstValue("Location")
                    .orElseThrow(() -> unreachable("HDFS chuyển hướng mà không nói đi đâu")));
            hosts.require(at.getHost(), at.getPort());
        }
        throw unreachable("HDFS chuyển hướng quá nhiều lần");
    }

    private HttpResponse<InputStream> send(URI url) {
        try {
            HttpResponse<InputStream> response =
                    http.send(HttpRequest.newBuilder(url).timeout(PATIENCE).build(), BodyHandlers.ofInputStream());
            if (response.statusCode() < 400) {
                return response;
            }
            try (InputStream in = response.body()) {
                String said = new String(in.readNBytes(2000), StandardCharsets.UTF_8);
                throw bad("HDFS từ chối (%d): %s", response.statusCode(), reason(said));
            }
        } catch (IOException e) {
            throw unreachable("Không nối được tới HDFS ở %s:%d", url.getHost(), url.getPort());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unreachable("Đang đọc HDFS thì bị dừng");
        }
    }

    private static String reason(String said) {
        try {
            return JSON.readTree(said).path("RemoteException").path("message").asString(said);
        } catch (JacksonException e) {
            return said;
        }
    }

    private static URI url(Config config, String path, String operation) {
        String encoded = Arrays.stream(path.split("/")).map(HdfsSource::encode).collect(Collectors.joining("/"));
        String user = config.username() == null || config.username().isBlank()
                ? ""
                : "&user.name=" + encode(config.username());
        return URI.create((config.tls() ? "https://" : "http://") + config.host() + ":" + config.port() + "/webhdfs/v1"
                + encoded + "?op=" + operation + user);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String join(String folder, String name) {
        return name.isEmpty() ? folder : folder.replaceAll("/+$", "") + "/" + name;
    }

    private static void close(InputStream in) {
        try {
            in.close();
        } catch (IOException e) {
            // Chỉ là phần thân của câu chuyển hướng.
        }
    }

    /** Đọc lần lượt từng file. Chỗ đang đọc gồm số dòng đã qua và tên file, ví dụ {@code 120 /kho/part-0001}. */
    private final class Reader implements RowReader {
        private final Config config;
        private final List<Item> files;
        private final String to;
        private int index;
        private RowReader current;
        private List<String> columns;
        private String position;

        Reader(Config config, Part part) {
            this.config = config;
            this.files = files(config);
            this.to = part.to();
            this.position = part.from();
            String from = path(part.from());
            // File xếp theo tên, nên mọi file đứng trước file đang đọc dở đều đã đọc xong.
            while (from != null && index < files.size() && files.get(index).path.compareTo(from) < 0) {
                index++;
            }
            boolean same = index < files.size() && files.get(index).path.equals(from);
            if (index < files.size()) {
                start(same ? rows(part.from()) : 0);
            }
        }

        private void start(long skip) {
            Item file = files.get(index);
            long until = file.path.equals(path(to)) ? rows(to) : Long.MAX_VALUE;
            current = config.format().read(open(config, file.path), file.size, skip, until);
            if (columns == null) {
                columns = current.columns();
            }
            check(
                    columns == null || columns.equals(current.columns()),
                    "Các file trong thư mục không có cùng những cột: %s",
                    file.path);
        }

        @Override
        public List<String> columns() {
            return columns;
        }

        @Override
        public SourceRow next() {
            while (current != null) {
                SourceRow sourceRow = current.next();
                Item file = files.get(index);
                if (sourceRow != null) {
                    position = current.position() + " " + file.path;
                    return files.size() == 1
                            ? sourceRow
                            : new SourceRow(
                                    file.path + ":" + sourceRow.place(), sourceRow.values(), sourceRow.problem());
                }
                current.close();
                current = null;
                if (file.path.equals(path(to)) || ++index == files.size()) {
                    return null;
                }
                start(0);
            }
            return null;
        }

        @Override
        public String position() {
            return position;
        }

        @Override
        public int percent() {
            return current == null ? 100 : (index * 100 + current.percent()) / files.size();
        }

        @Override
        public void close() {
            if (current != null) {
                current.close();
            }
        }

        private static String path(String position) {
            return position == null ? null : position.substring(position.indexOf(' ') + 1);
        }

        private static long rows(String position) {
            return Long.parseLong(position.substring(0, position.indexOf(' ')));
        }
    }
}
