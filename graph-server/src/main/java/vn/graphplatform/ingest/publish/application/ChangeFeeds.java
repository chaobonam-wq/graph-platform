package vn.graphplatform.ingest.publish.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.Optional;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.errors.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.graphdata.api.GraphChangeReader;

/** Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào. */
@Service
public class ChangeFeeds {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeFeeds.class);

    private final GraphChangeReader outbox;
    private final KafkaAdmin kafka;
    private final String servers;
    private final String prefix;

    ChangeFeeds(
            GraphChangeReader outbox,
            KafkaAdmin kafka,
            @Value("${spring.kafka.bootstrap-servers:}") String servers,
            @Value("${graph.changes.topic-prefix}") String prefix) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.servers = servers;
        this.prefix = prefix;
    }

    /** Người vận hành đã khai báo máy chủ Kafka chưa. */
    public boolean ready() {
        return !servers.isBlank();
    }

    /** Tên không gian và đồ thị không có dấu gạch ngang, nên hai đồ thị không bao giờ trùng topic. */
    public String topic(Graph graph) {
        return prefix + "-" + graph.space() + "-" + graph.name();
    }

    public void change(Graph graph, Changes changes) {
        check(changes != null, "Hãy chọn OFF, IDS hoặc FULL");
        if (changes != Changes.OFF) {
            check(
                    ready(),
                    "Máy chủ này chưa khai báo Kafka. Người vận hành cần đặt GRAPH_KAFKA_SERVERS rồi khởi động lại");
            prepare(topic(graph));
        }
        if (changes != graph.changes()) {
            outbox.change(graph, changes);
        }
    }

    /** Có topic thì mới cho bật, để lỗi về quyền hay địa chỉ hiện ra ngay chứ không đợi tới lúc gửi. */
    private void prepare(String topic) {
        try {
            // Không nói số phân vùng thì Kafka dùng số mặc định của nó. Topic có sẵn thì giữ nguyên.
            kafka.createOrModifyTopics(new NewTopic(topic, Optional.empty(), Optional.empty()));
            kafka.describeTopics(topic);
        } catch (KafkaException | org.apache.kafka.common.KafkaException e) {
            LOG.warn("Chưa chuẩn bị được topic {}", topic, e);
            throw bad("Chưa dùng được topic '%s' của Kafka: %s", topic, reason(e));
        }
    }

    public static String reason(Throwable error) {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(error);
        String text = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
        return cause instanceof TimeoutException ? "Kafka không trả lời (" + text + ")" : text;
    }
}
