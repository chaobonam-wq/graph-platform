package vn.graphplatform.cluster.config;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.cluster.model.ClusterMember;

/**
 * @param id tên của máy này, là một trong các tên ở {@code servers}. Máy thêm vào một cụm đang chạy thì viết đủ cả địa
 *     chỉ, như {@code d=10.0.0.4:8080:9080}, còn {@code servers} giữ nguyên như ở các máy kia; nhờ vậy nó biết phải chờ
 *     được thêm vào
 * @param servers mọi máy của cụm, xem {@link ClusterMember}. Chỉ dùng ở lần chạy đầu; sau đó thêm bớt máy trên giao
 *     diện
 * @param directory nơi để nhật ký chung
 * @param secret mật khẩu chung của các máy chủ, để chúng tin nhau khi chuyển yêu cầu và chép dữ liệu
 * @param largestWrite một lần ghi lớn nhất được gửi qua nhật ký
 * @param electionTimeout không nghe tin máy chính chừng này thì bầu máy khác
 */
@ConfigurationProperties("graph.cluster")
public record ClusterSettings(
        @DefaultValue("false") boolean enabled,
        String id,
        @DefaultValue List<String> servers,
        @DefaultValue("./data/raft") Path directory,
        String secret,
        @DefaultValue("64MB") DataSize largestWrite,
        @DefaultValue("1s") Duration electionTimeout) {
    private static final int SHORTEST_SECRET = 16;

    public ClusterSettings {
        directory = directory.toAbsolutePath().normalize();
        if (enabled) {
            List<ClusterMember> members =
                    servers.stream().map(ClusterMember::parse).toList();
            need(
                    members.stream().map(ClusterMember::id).distinct().count() == members.size(),
                    "graph.cluster.servers có hai máy trùng tên");
            need(id != null, "Chưa đặt graph.cluster.id");
            String name = isNew(id) ? ClusterMember.parse(id).id() : id;
            boolean known = members.stream().anyMatch(member -> member.id().equals(name));
            need(
                    known != isNew(id),
                    known
                            ? "Tên '" + name
                                    + "' đã có trong graph.cluster.servers, hãy bỏ phần địa chỉ ở graph.cluster.id"
                            : "graph.cluster.id phải là tên của một máy trong graph.cluster.servers, hoặc "
                                    + "viết đủ như d=10.0.0.4:8080:9080 nếu là máy mới");
            need(
                    secret != null && secret.length() >= SHORTEST_SECRET,
                    "graph.cluster.secret phải dài từ " + SHORTEST_SECRET + " ký tự");
        }
    }

    private static void need(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException(message);
        }
    }

    private static boolean isNew(String id) {
        return id.contains("=");
    }

    /**
     * Những máy lập nên cụm. Trống nếu máy này được thêm vào sau: nó không tự nhận mình ở trong cụm mà chờ máy chính
     * gọi.
     */
    public List<ClusterMember> founders() {
        return isNew(id) ? List.of() : members();
    }

    private List<ClusterMember> members() {
        return servers.stream().map(ClusterMember::parse).toList();
    }

    public ClusterMember self() {
        if (isNew(id)) {
            return ClusterMember.parse(id);
        }
        return members().stream()
                .filter(clusterMember -> clusterMember.id().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
