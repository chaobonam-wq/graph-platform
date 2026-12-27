package vn.graphplatform.cluster.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.util.unit.DataSize;
import vn.graphplatform.cluster.model.ClusterMember;
import vn.graphplatform.shared.error.DomainException;

class ClusterSettingsTest {
    private static final List<String> SERVERS = List.of("a=10.0.0.1:8081:9081", "b=may-b.noi-bo", "c=[::1]:8083");
    private static final String SECRET = "0123456789abcdef";

    private static ClusterSettings settings(String id, List<String> servers, String secret) {
        return new ClusterSettings(
                true, id, servers, Path.of("raft"), secret, DataSize.ofMegabytes(1), Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("OPS-5: địa chỉ máy chủ viết gọn được, bỏ cổng thì lấy cổng thường dùng")
    void members() {
        ClusterSettings settings = settings("b", SERVERS, SECRET);
        assertThat(settings.founders())
                .containsExactly(
                        new ClusterMember("a", "10.0.0.1", 8081, 9081),
                        new ClusterMember("b", "may-b.noi-bo", 8080, 9080),
                        new ClusterMember("c", "[::1]", 8083, 9080));
        assertThat(settings.self().httpAddress()).isEqualTo("may-b.noi-bo:8080");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a", "a=", "a=h:0", "a=h:70000", "a=h:1:2:3", "A=h", "a=h'x", "a=h h", "=h"})
    @DisplayName("OPS-5: địa chỉ máy chủ viết sai thì báo ngay")
    void wrongMember(String text) {
        assertThatThrownBy(() -> ClusterMember.parse(text)).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("OPS-5: máy thêm vào sau thì viết đủ địa chỉ của mình, và không tự nhận là đã ở trong cụm")
    void newcomer() {
        ClusterSettings settings = settings("d=10.0.0.4:8084:9084", SERVERS, SECRET);
        assertThat(settings.self()).isEqualTo(new ClusterMember("d", "10.0.0.4", 8084, 9084));
        assertThat(settings.founders()).isEmpty();
    }

    @Test
    @DisplayName("OPS-5: cấu hình cụm sai thì không khởi động, và nói rõ sai ở đâu")
    void mistakes() {
        assertThatThrownBy(() -> settings("x", SERVERS, SECRET)).hasMessageContaining("graph.cluster.id");
        assertThatThrownBy(() -> settings(null, SERVERS, SECRET)).hasMessageContaining("graph.cluster.id");
        assertThatThrownBy(() -> settings("a=10.0.0.9", SERVERS, SECRET)).hasMessageContaining("'a' đã có");
        assertThatThrownBy(() -> settings("a", List.of("a=h", "a=k"), SECRET)).hasMessageContaining("trùng tên");
        assertThatThrownBy(() -> settings("a", SERVERS, "ngắn")).hasMessageContaining("graph.cluster.secret");
    }
}
