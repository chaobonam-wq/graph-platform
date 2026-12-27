package vn.graphplatform.cluster.web;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.raft.RaftNode;

/** Chưa biết ai là máy chính thì mọi yêu cầu tới máy này đều phải chờ, nên bộ cân bằng tải nên gửi sang máy khác. */
@Component("cluster")
@ConditionalOnBooleanProperty("graph.cluster.enabled")
class ClusterHealth implements HealthIndicator {
    private final RaftNode node;

    ClusterHealth(RaftNode node) {
        this.node = node;
    }

    @Override
    public Health health() {
        if (node.stopped()) {
            return Health.down()
                    .withDetail("reason", "Máy này đã bị bỏ khỏi cụm hoặc đã dừng vì lỗi, xem nhật ký")
                    .build();
        }
        String leader = node.leaderAddress();
        return leader == null
                ? Health.outOfService().build()
                : Health.up().withDetail("leader", leader).build();
    }
}
