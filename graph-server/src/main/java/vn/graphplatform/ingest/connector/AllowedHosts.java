package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo. Thiếu danh sách này thì ai tạo được
 * nguồn cũng mượn được máy chủ để dò mạng nội bộ.
 */
@Component
class AllowedHosts {
    /** Tên máy, địa chỉ IPv4, hoặc địa chỉ IPv6 trong ngoặc vuông. */
    private static final String NAME = "[A-Za-z0-9._-]{1,253}|\\[[0-9A-Fa-f:.]{2,45}]";

    private final Set<String> hosts;

    /** @param hosts mỗi mục là {@code máy} (mọi cổng) hoặc {@code máy:cổng} */
    AllowedHosts(@Value("${graph.ingest.hosts:}") Set<String> hosts) {
        this.hosts = hosts.stream()
                .map(host -> host.strip().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    void require(String host, int port) {
        check(host != null && host.matches(NAME), "Tên máy chủ '%s' không hợp lệ", host);
        check(port > 0 && port < 65536, "Cổng %d không hợp lệ", port);
        String name = host.toLowerCase(Locale.ROOT);
        check(
                hosts.contains(name) || hosts.contains(name + ":" + port),
                "Máy chủ này chưa được phép nối tới %s:%d. Người quản trị cần thêm "
                        + "địa chỉ đó vào GRAPH_INGEST_HOSTS rồi khởi động lại",
                host,
                port);
    }
}
