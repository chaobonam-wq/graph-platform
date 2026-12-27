package vn.graphplatform.graphdata.write;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import vn.graphplatform.schema.model.Label;

/** Một đỉnh hoặc cạnh sống tới lúc nào. */
public final class ExpirationPolicy {
    private final long now;

    ExpirationPolicy(long now) {
        this.now = now;
    }

    /** Thời hạn tính từ thuộc tính mốc, hoặc từ lần ghi này. 0 là không hết hạn. */
    long expiry(Label label, Map<String, Object> properties) {
        if (label.ttl() == 0) {
            return 0;
        }
        Object start = label.ttlStartTime() == null ? null : properties.get(label.ttlStartTime());
        long from = start instanceof LocalDateTime time
                ? time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : now;
        return Math.max(1, from + label.ttl());
    }
}
