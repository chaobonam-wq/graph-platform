package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.kafka.clients.consumer.CloseOptions;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.SaslConfigs;
import org.apache.kafka.common.config.SslConfigs;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;

/**
 * Một topic của Kafka. Đã đọc tới đâu thì ghi cùng giao dịch với dữ liệu trong đồ thị, nên mỗi tin được ghi đúng một
 * lần; số báo lại cho Kafka chỉ để người vận hành Kafka theo dõi.
 */
@Component
public class KafkaSource implements Source<KafkaSource.Config> {
    private static final Logger LOG = LoggerFactory.getLogger(KafkaSource.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration WAIT = Duration.ofMillis(500);
    private static final long PATIENCE = Duration.ofSeconds(60).toNanos();
    /** Khóa và giờ gửi của tin, thêm vào các cột đọc được từ nội dung. */
    public static final String KEY = "~key";

    public static final String TIME = "~time";

    enum Login {
        NONE(null, null),
        PLAIN("PLAIN", "org.apache.kafka.common.security.plain.PlainLoginModule"),
        SCRAM_SHA_256("SCRAM-SHA-256", "org.apache.kafka.common.security.scram.ScramLoginModule"),
        SCRAM_SHA_512("SCRAM-SHA-512", "org.apache.kafka.common.security.scram.ScramLoginModule");

        private final String mechanism;
        private final String module;

        Login(String mechanism, String module) {
            this.mechanism = mechanism;
            this.module = module;
        }
    }

    /**
     * @param servers các máy chủ Kafka, dạng {@code máy:cổng} cách nhau bằng dấu phẩy
     * @param newOnly lần đầu chỉ đọc những tin gửi từ lúc này, bỏ qua tin đã có
     */
    public record Config(
            String servers, String topic, boolean newOnly, boolean tls, Login login, String username, Format format) {
        public Config {
            login = login == null ? Login.NONE : login;
        }
    }

    private final AllowedHosts hosts;

    KafkaSource(AllowedHosts hosts) {
        this.hosts = hosts;
    }

    @Override
    public Type type() {
        return Type.KAFKA;
    }

    @Override
    public Class<Config> config() {
        return Config.class;
    }

    @Override
    public void validate(String space, Config config) {
        check(config.servers() != null && !config.servers().isBlank(), "Chưa có địa chỉ Kafka");
        for (String server : config.servers().split(",")) {
            int colon = server.lastIndexOf(':');
            check(
                    colon > 0 && server.strip().matches(".*:\\d{1,5}"),
                    "Địa chỉ Kafka '%s' phải có dạng máy:cổng",
                    server.strip());
            hosts.require(
                    server.substring(0, colon).strip(),
                    Integer.parseInt(server.substring(colon + 1).strip()));
        }
        check(config.topic() != null && config.topic().matches("[A-Za-z0-9._-]{1,249}"), "Tên topic không hợp lệ");
        check(config.format() != null, "Chưa chọn định dạng của tin");
        config.format().validate();
        check(
                config.format().kind() != Format.Kind.CSV
                        || !config.format().columns().isEmpty(),
                "Tin viết kiểu CSV thì phải khai báo tên các cột");
    }

    @Override
    public String target(Config config) {
        return "%s %s %s %s".formatted(config.servers(), config.tls(), config.login(), config.username());
    }

    @Override
    public RowReader open(String space, Config config, String password, Part part) {
        KafkaConsumer<byte[], byte[]> consumer;
        try {
            consumer = new KafkaConsumer<>(
                    options(config, password, part.reader()), new ByteArrayDeserializer(), new ByteArrayDeserializer());
        } catch (KafkaException e) {
            throw bad("Không tạo được kết nối tới Kafka: %s", reason(e));
        }
        try {
            return new Reader(consumer, config, part);
        } catch (KafkaException e) {
            close(consumer);
            throw unreachable("Không đọc được Kafka ở %s: %s", config.servers(), reason(e));
        } catch (RuntimeException e) {
            close(consumer);
            throw e;
        }
    }

    private static Map<String, Object> options(Config config, String password, String reader) {
        Map<String, Object> options = new HashMap<>();
        options.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, config.servers());
        options.put(ConsumerConfig.GROUP_ID_CONFIG, "graph-platform-" + reader);
        options.put(ConsumerConfig.CLIENT_ID_CONFIG, "graph-platform-" + reader);
        options.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        options.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "none");
        options.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        options.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 1000);
        options.put(ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 15_000);
        options.put(ConsumerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10_000);
        options.put(
                "security.protocol",
                (config.login() == Login.NONE ? "" : "SASL_") + (config.tls() ? "SSL" : "PLAINTEXT"));
        if (config.tls()) {
            options.put(SslConfigs.SSL_ENDPOINT_IDENTIFICATION_ALGORITHM_CONFIG, "https");
        }
        if (config.login() != Login.NONE) {
            options.put(SaslConfigs.SASL_MECHANISM, config.login().mechanism);
            options.put(
                    SaslConfigs.SASL_JAAS_CONFIG,
                    "%s required username=%s password=%s;"
                            .formatted(config.login().module, quoted(config.username()), quoted(password)));
        }
        return options;
    }

    /** Tên và mật khẩu nằm trong một dòng cấu hình, nên dấu nháy trong đó không được làm hỏng dòng này. */
    private static String quoted(String text) {
        return '"' + (text == null ? "" : text.replace("\\", "\\\\").replace("\"", "\\\"")) + '"';
    }

    /** Kafka không trả lời thì cũng không chờ lâu, vì không có gì cần báo cho nó. */
    private static void close(KafkaConsumer<?, ?> consumer) {
        consumer.close(CloseOptions.timeout(Duration.ofSeconds(5)));
    }

    private static String reason(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }

    private final class Reader implements RowReader {
        private final KafkaConsumer<byte[], byte[]> consumer;
        private final Config config;
        private final boolean live;
        /** Partition → tin kế tiếp cần đọc. Đây là chỗ đang đọc. */
        private final Map<Integer, Long> next = new TreeMap<>();

        private final Map<TopicPartition, Long> ends;
        private Iterator<ConsumerRecord<byte[], byte[]>> waiting =
                List.<ConsumerRecord<byte[], byte[]>>of().iterator();
        /** Câu báo về những tin Kafka đã xóa trước khi kịp đọc. */
        private final Iterator<SourceRow> lost;

        private final long first;

        Reader(KafkaConsumer<byte[], byte[]> consumer, Config config, Part part) {
            this.consumer = consumer;
            this.config = config;
            this.live = part.live();
            List<PartitionInfo> partitions = consumer.partitionsFor(config.topic());
            check(partitions != null && !partitions.isEmpty(), "Kafka không có topic '%s'", config.topic());
            // Kafka tự nói các máy chủ của nó nằm ở đâu, nên phải xem lại những địa chỉ đó.
            partitions.stream()
                    .map(PartitionInfo::leader)
                    .filter(node -> node != null && !node.isEmpty())
                    .distinct()
                    .forEach(node -> hosts.require(node.host(), node.port()));
            List<TopicPartition> all = partitions.stream()
                    .map(info -> new TopicPartition(info.topic(), info.partition()))
                    .toList();
            consumer.assign(all);
            Map<TopicPartition, Long> starts = consumer.beginningOffsets(all);
            ends = consumer.endOffsets(all);
            Map<Integer, Long> from = part.from() == null
                    ? Map.of()
                    : JSON.readValue(part.from(), new TypeReference<Map<Integer, Long>>() {});
            List<SourceRow> missed = new ArrayList<>();
            for (TopicPartition partition : all) {
                long start = starts.get(partition);
                long at = start;
                if (from.containsKey(partition.partition())) {
                    at = from.get(partition.partition());
                } else if (config.newOnly() && from.isEmpty()) {
                    // Partition mới thêm sau lần đọc trước thì vẫn đọc từ đầu, kể cả khi chỉ lấy tin mới.
                    at = ends.get(partition);
                }
                check(
                        at <= ends.get(partition),
                        "Topic '%s' đã được tạo lại nên không đọc tiếp được, hãy chạy lại từ đầu",
                        config.topic());
                if (at < start) {
                    missed.add(SourceRow.broken(
                            partition.partition() + ":" + at,
                            "",
                            "Kafka đã xóa các tin từ số " + at + " tới " + (start - 1) + " trước khi kịp đọc"));
                    at = start;
                }
                consumer.seek(partition, at);
                next.put(partition.partition(), at);
            }
            lost = missed.iterator();
            first = sum(next);
        }

        @Override
        public List<String> columns() {
            return null;
        }

        @Override
        public SourceRow next() {
            if (lost.hasNext()) {
                return lost.next();
            }
            try {
                long giveUp = System.nanoTime() + PATIENCE;
                while (true) {
                    while (waiting.hasNext()) {
                        ConsumerRecord<byte[], byte[]> message = waiting.next();
                        next.put(message.partition(), message.offset() + 1);
                        // Tin không có nội dung là cách Kafka báo khóa này đã bị xóa.
                        if (message.value() != null) {
                            return row(message);
                        }
                    }
                    if (!live && ended()) {
                        return null;
                    }
                    waiting = consumer.poll(WAIT).iterator();
                    if (live && !waiting.hasNext()) {
                        return null;
                    }
                    if (waiting.hasNext()) {
                        giveUp = System.nanoTime() + PATIENCE;
                    } else if (System.nanoTime() > giveUp) {
                        throw unreachable("Kafka không gửi thêm tin nào dù topic '%s' chưa hết", config.topic());
                    }
                }
            } catch (KafkaException e) {
                throw unreachable("Đang đọc Kafka thì gặp lỗi: %s", reason(e));
            }
        }

        private boolean ended() {
            return ends.entrySet().stream().allMatch(end -> consumer.position(end.getKey()) >= end.getValue());
        }

        private SourceRow row(ConsumerRecord<byte[], byte[]> message) {
            SourceRow sourceRow = config.format().parse(message.partition() + ":" + message.offset(), message.value());
            if (sourceRow.problem() != null) {
                return sourceRow;
            }
            Map<String, Object> values = new LinkedHashMap<>(sourceRow.values());
            if (message.key() != null) {
                values.put(
                        KEY,
                        new String(message.key(), Format.charset(config.format().charset())));
            }
            values.put(TIME, message.timestamp());
            return SourceRow.of(sourceRow.place(), values);
        }

        @Override
        public String position() {
            return JSON.writeValueAsString(next);
        }

        @Override
        public int percent() {
            if (live) {
                return -1;
            }
            long all = ends.values().stream().mapToLong(Long::longValue).sum() - first;
            return all <= 0 ? 100 : (int) Math.min(100, (sum(next) - first) * 100 / all);
        }

        private static long sum(Map<Integer, Long> offsets) {
            return offsets.values().stream().mapToLong(Long::longValue).sum();
        }

        @Override
        public void written() {
            Map<TopicPartition, OffsetAndMetadata> offsets = new HashMap<>();
            next.forEach((partition, offset) ->
                    offsets.put(new TopicPartition(config.topic(), partition), new OffsetAndMetadata(offset)));
            consumer.commitAsync(offsets, (done, error) -> {
                if (error != null) {
                    LOG.debug("Kafka chưa nhận số đã đọc tới của topic {}", config.topic(), error);
                }
            });
        }

        @Override
        public void close() {
            KafkaSource.close(consumer);
        }
    }
}
