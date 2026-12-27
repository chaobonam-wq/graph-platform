package vn.graphplatform.cluster.raft;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Trọn bộ kho của một máy chủ gửi sang máy khác, dùng khi máy đó mới vào hoặc tụt lại quá xa. Trên đường đi nó là một
 * file zip: dòng đầu cho biết đang ở đâu trong nhật ký và có những kho nào, rồi tới từng file, cuối cùng là một mục
 * trống để biết đã nhận đủ.
 */
final class FullCopy {
    static final String PATH = "/cluster/snapshot";
    static final String SECRET = "X-Graph-Secret";
    private static final String CONTENTS = "contents";
    private static final String END = "end";
    private static final Duration CONNECT = Duration.ofSeconds(5);

    /** @param stores tên mọi kho phải có */
    record Contents(LogPosition position, List<String> stores) {
        List<String> lines() {
            List<String> lines = new ArrayList<>(List.of(position.toString()));
            lines.addAll(stores);
            return lines;
        }

        static Contents parse(List<String> lines) {
            return new Contents(
                    LogPosition.parse(lines.getFirst()),
                    lines.subList(1, lines.size()).stream()
                            .filter(line -> !line.isBlank())
                            .toList());
        }
    }

    private FullCopy() {}

    /** @param folder mỗi thư mục con là một kho */
    static void write(Contents contents, Path folder, OutputStream out) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        // File của RocksDB đã nén sẵn rồi.
        zip.setLevel(Deflater.NO_COMPRESSION);
        zip.putNextEntry(new ZipEntry(CONTENTS));
        zip.write(String.join("\n", contents.lines()).getBytes(StandardCharsets.UTF_8));
        for (String store : contents.stores()) {
            for (Path file : files(folder.resolve(store))) {
                zip.putNextEntry(new ZipEntry(store + "/" + file.getFileName()));
                Files.copy(file, zip);
            }
        }
        zip.putNextEntry(new ZipEntry(END));
        zip.finish();
        out.flush();
    }

    /**
     * Chép từ một máy khác về thư mục trống {@code into}.
     *
     * @return null nếu máy đó còn chưa tới thay đổi số {@code atLeast}, chép về cũng không đủ
     */
    static Contents fetch(String httpAddress, String secret, long atLeast, Path into)
            throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(CONNECT).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://" + httpAddress + PATH))
                    .header(SECRET, secret)
                    .build();
            HttpResponse<InputStream> answer = client.send(request, BodyHandlers.ofInputStream());
            try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(answer.body(), 1 << 16))) {
                if (answer.statusCode() != 200) {
                    throw new IOException(httpAddress + " trả lời " + answer.statusCode());
                }
                ZipEntry first = zip.getNextEntry();
                if (first == null || !first.getName().equals(CONTENTS)) {
                    throw new IOException(httpAddress + " gửi về thứ không hiểu được");
                }
                Contents contents = Contents.parse(new String(zip.readAllBytes(), StandardCharsets.UTF_8)
                        .lines()
                        .toList());
                if (contents.position().index() < atLeast) {
                    return null;
                }
                for (String store : contents.stores()) {
                    Files.createDirectories(into.resolve(store));
                }
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    if (entry.getName().equals(END)) {
                        return contents;
                    }
                    Path file = into.resolve(entry.getName()).normalize();
                    if (!file.startsWith(into)) {
                        throw new IOException("Tên file lạ: " + entry.getName());
                    }
                    Files.copy(zip, file);
                }
                throw new IOException("Đường truyền từ " + httpAddress + " bị đứt giữa chừng");
            }
        }
    }

    private static List<Path> files(Path folder) throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(Files::isRegularFile).sorted().toList();
        }
    }
}
