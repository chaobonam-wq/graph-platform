package vn.graphplatform.ingest.publish.integration;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.graphdata.api.GraphChangeReader;
import vn.graphplatform.graphdata.api.GraphChangeReader.Row;
import vn.graphplatform.ingest.publish.application.ChangeFeeds;
import vn.graphplatform.ingest.publish.domain.ChangeEvents;
import vn.graphplatform.ingest.publish.domain.ChangeEvents.Event;

/**
 * Lấy thay đổi đang chờ trong {@link GraphChangeReader} gửi vào Kafka, Kafka nhận đủ rồi mới xóa. Hỏng giữa chừng thì
 * gửi lại, nên bên nhận có thể gặp một tin hai lần nhưng không bao giờ thiếu. Trong cụm thì chỉ máy chính gửi.
 */
@Component
public class ChangeSender {
    private static final Logger LOG = LoggerFactory.getLogger(ChangeSender.class);
    private static final int AT_ONCE = 5000;
    /** Một đồ thị đổi liên tục không được chiếm hết lượt của những đồ thị khác. */
    private static final int ROUNDS = 20;

    /**
     * @param sentAt lần gửi được gần nhất kể từ khi máy này làm máy chính, null là chưa có
     * @param error vì sao đang không gửi được, null là vẫn ổn
     */
    public record State(LocalDateTime sentAt, String error) {}

    private static final State NOTHING = new State(null, null);

    private final ChangeFeeds feeds;
    private final GraphChangeReader outbox;
    private final GraphSettings settings;
    private final KafkaTemplate<String, byte[]> kafka;
    private final Map<Long, State> states = new ConcurrentHashMap<>();

    ChangeSender(
            ChangeFeeds feeds, GraphChangeReader outbox, GraphSettings settings, KafkaTemplate<String, byte[]> kafka) {
        this.feeds = feeds;
        this.outbox = outbox;
        this.settings = settings;
        this.kafka = kafka;
    }

    public State state(Graph graph) {
        return states.getOrDefault(graph.id(), NOTHING);
    }

    @EventListener(LeadershipTaken.class)
    void onLeadershipTaken() {
        states.clear();
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        states.remove(event.graph().id());
    }

    @Scheduled(fixedDelayString = "${graph.changes.send-every:500ms}")
    void sendAll() {
        if (feeds.ready()) {
            settings.sending().forEach(this::send);
        }
    }

    private void send(Graph graph) {
        try {
            for (int i = 0; i < ROUNDS; i++) {
                List<Row> rows = outbox.first(graph, AT_ONCE);
                if (rows.isEmpty()) {
                    return;
                }
                send(graph, rows);
                outbox.sent(graph, rows);
                if (states.put(graph.id(), new State(LocalDateTime.now(), null)) instanceof State old
                        && old.error() != null) {
                    LOG.info("Lại gửi được thay đổi của đồ thị {} ra Kafka", graph.name());
                }
            }
        } catch (RuntimeException e) {
            State before = state(graph);
            states.put(graph.id(), new State(before.sentAt(), ChangeFeeds.reason(e)));
            // Kafka hỏng thì lần nào cũng lỗi, nên chỉ ghi lần đầu.
            if (before.error() == null) {
                LOG.warn("Chưa gửi được thay đổi của đồ thị {} ra Kafka, sẽ thử lại", graph.name(), e);
            }
        }
    }

    private void send(Graph graph, List<Row> rows) {
        String topic = feeds.topic(graph);
        List<CompletableFuture<?>> sending = new ArrayList<>();
        for (Row row : rows) {
            for (Event event : ChangeEvents.of(graph, row)) {
                if (event.key() != null) {
                    sending.add(send(topic, null, event));
                } else {
                    // Mỗi phân vùng một bản, để ai đọc phân vùng nào cũng biết từ chỗ đó là bắt đầu lại.
                    kafka.partitionsFor(topic)
                            .forEach(partition -> sending.add(send(topic, partition.partition(), event)));
                }
            }
        }
        kafka.flush();
        CompletableFuture.allOf(sending.toArray(CompletableFuture[]::new)).join();
    }

    private CompletableFuture<?> send(String topic, Integer partition, Event event) {
        return kafka.send(new ProducerRecord<>(
                topic,
                partition,
                null,
                event.key(),
                event.body(),
                List.of(new RecordHeader("content-type", ChangeEvents.CONTENT_TYPE.getBytes(StandardCharsets.UTF_8)))));
    }
}
