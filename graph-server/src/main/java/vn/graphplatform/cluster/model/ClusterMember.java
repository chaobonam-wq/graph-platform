package vn.graphplatform.cluster.model;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Một máy chủ của cụm. Viết gọn là {@code a=10.0.0.1:8080:9080}; hai cổng bỏ được nếu dùng đúng như ví dụ.
 *
 * @param httpPort cổng của API, các máy khác chuyển yêu cầu tới đây
 * @param raftPort cổng riêng để các máy chủ nói chuyện với nhau
 */
public record ClusterMember(String id, String host, int httpPort, int raftPort) {
    private static final Pattern SHAPE = Pattern.compile(
            "([a-z0-9][a-z0-9_-]{0,31})=([A-Za-z0-9._-]+|\\[[0-9a-fA-F:.]+])(?::(\\d{1,5})(?::(\\d{1,5}))?)?");

    public static ClusterMember parse(String text) {
        Matcher found = SHAPE.matcher(text.strip());
        check(found.matches(), "Không hiểu máy chủ '%s', phải viết như a=10.0.0.1:8080:9080", text);
        return new ClusterMember(
                found.group(1), found.group(2), port(found.group(3), 8080), port(found.group(4), 9080));
    }

    private static int port(String text, int usual) {
        int port = text == null ? usual : Integer.parseInt(text);
        check(port > 0 && port < 65536, "Cổng %d không dùng được", port);
        return port;
    }

    public String httpAddress() {
        return host + ":" + httpPort;
    }

    public String raftAddress() {
        return host + ":" + raftPort;
    }
}
