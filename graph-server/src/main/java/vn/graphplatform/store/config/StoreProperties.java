package vn.graphplatform.store.config;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * @param directory nơi chứa dữ liệu của mọi đồ thị
 * @param cache bộ nhớ đệm khi đọc, dùng chung cho mọi đồ thị. Để trống là một phần tám bộ nhớ của máy, ít nhất 256MB
 * @param writeBuffer bộ nhớ giữ dữ liệu mới trước khi đẩy xuống file, dùng chung cho mọi đồ thị
 * @param sync true là mỗi giao dịch chờ ổ đĩa ghi xong mới báo thành công, nên mất điện cũng không mất dữ liệu
 * @param lockTimeout chờ giao dịch khác nhả khóa tối đa bao lâu
 */
@ConfigurationProperties("graph.store")
public record StoreProperties(
        @DefaultValue("./data/graphs") Path directory,
        DataSize cache,
        @DefaultValue("128MB") DataSize writeBuffer,
        @DefaultValue("true") boolean sync,
        @DefaultValue("5s") Duration lockTimeout) {
    public StoreProperties {
        if (cache == null) {
            cache = DataSize.ofBytes(Math.max(256L << 20, memory() / 8));
        }
    }

    /** Bộ nhớ của máy, hoặc phần được cấp nếu chạy trong container. */
    private static long memory() {
        return ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getTotalMemorySize();
    }
}
