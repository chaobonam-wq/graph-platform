package vn.graphplatform.ingest.job.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.admin.RecordsToDelete;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.KafkaSource;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.job.domain.ImportRun.Status;
import vn.graphplatform.ingest.job.persistence.ImportJobRepository;
import vn.graphplatform.ingest.load.ErrorFile;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/** Đọc từ một máy chủ Kafka thật chạy ngay trong kiểm thử. */
@AppTest
class LiveImportsTest {
    private static final Format JSON = new Format(Format.Kind.JSON, null, null, false, false, null);
    private static final String SUM = """
            {"vertices": [{"label": "người", "fields": {"mã": "mã", "tiền": "tiền"}, "merges": {"tiền": "SUM"}},
                          {"label": "người", "fields": {"mã": "tới"}}],
             "edges": [{"label": "chuyển", "source": ["mã"], "target": ["tới"]}]}""";

    private static EmbeddedKafkaKraftBroker kafka;
    private static KafkaProducer<String, String> producer;
    private static Admin admin;

    @Autowired
    Sheets sheets;

    @Autowired
    ImportJobRepository jobs;

    @Autowired
    LiveImports streams;

    @BeforeAll
    static void start() {
        kafka = new EmbeddedKafkaKraftBroker(1, 3);
        kafka.afterPropertiesSet();
        Map<String, Object> options = Map.of("bootstrap.servers", kafka.getBrokersAsString());
        // Topic vừa tạo có thể chưa sẵn sàng. Gửi từng gói một thì gói bị từ chối được gửi lại trước gói sau, không bị
        // sai thứ tự.
        Map<String, Object> inOrder = new HashMap<>(options);
        inOrder.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);
        producer = new KafkaProducer<>(inOrder, new StringSerializer(), new StringSerializer());
        admin = Admin.create(new HashMap<>(options));
    }

    @AfterAll
    static void stop() {
        producer.close();
        admin.close();
        kafka.destroy();
    }

    private static String topic() throws ExecutionException, InterruptedException {
        String topic = Sheets.name();
        admin.createTopics(List.of(new NewTopic(topic, 3, (short) 1))).all().get();
        return topic;
    }

    private static void send(String topic, int from, int to) {
        for (int i = from; i < to; i++) {
            producer.send(new ProducerRecord<>(
                    topic, "k" + i, "{\"mã\":\"p%d\",\"tiền\":%d,\"tới\":\"p%d\"}".formatted(i % 10, i, (i + 1) % 10)));
        }
        producer.flush();
    }

    private Datasource source(String topic, boolean newOnly, Format format) {
        return sheets.source(
                Source.Type.KAFKA,
                new KafkaSource.Config(kafka.getBrokersAsString(), topic, newOnly, false, null, null, format),
                null);
    }

    private long total(Graph graph) {
        return sheets.people(graph, "tiền").values().stream()
                .mapToLong(value -> value instanceof Long number ? number : 0)
                .sum();
    }

    private long rows(ImportRun run) {
        return sheets.runs.findById(run.id()).orElseThrow().rowsRead();
    }

    private static void until(BooleanSupplier done) {
        for (int i = 0; !done.getAsBoolean(); i++) {
            assertThat(i).as("chờ quá lâu").isLessThan(1500);
            Sheets.sleep(20);
        }
    }

    private static long sum(int to) {
        return (long) to * (to - 1) / 2;
    }

    @Test
    @DisplayName("ING-2, ING-4: mỗi lần chạy đọc hết các tin đang có, lần sau đọc tiếp, mỗi tin tính đúng một lần")
    void batches() throws Exception {
        String topic = topic();
        send(topic, 0, 2500);
        producer.send(new ProducerRecord<>(topic, "k", "hỏng")).get();
        producer.send(new ProducerRecord<>(topic, "k", null)).get();
        Graph graph = sheets.graph();
        Datasource source = source(topic, false, JSON);
        assertThat(sheets.datasources.preview(source).columns())
                .contains("mã", "tiền", "tới", KafkaSource.KEY, KafkaSource.TIME);
        ImportJob job = sheets.job(graph, source, SUM, true, Schedule.MANUAL);
        ImportRun first = sheets.succeed(graph, job);
        assertThat(List.of(first.rowsRead(), first.rowsFailed())).containsExactly(2501L, 1L);
        assertThat(total(graph)).isEqualTo(sum(2500));
        assertThat(sheets.edges(graph, "chuyển")).hasSize(10);
        assertThat(sheets.succeed(graph, job).rowsRead()).isZero();
        send(topic, 2500, 2600);
        assertThat(sheets.succeed(graph, job).rowsRead()).isEqualTo(100);
        assertThat(total(graph)).isEqualTo(sum(2600));
        // Kafka cũng được báo đã đọc tới đâu, để người vận hành Kafka theo dõi.
        long told = admin
                .listConsumerGroupOffsets("graph-platform-import-" + job.id())
                .partitionsToOffsetAndMetadata()
                .get()
                .values()
                .stream()
                .mapToLong(offset -> offset.offset())
                .sum();
        assertThat(told).isPositive();
    }

    @Test
    @DisplayName("ING-4: chạy suốt thì tin tới là nhập ngay; tắt mở máy chủ, bấm dừng "
            + "rồi chạy lại vẫn không thiếu và không lặp")
    void live() throws Exception {
        String topic = topic();
        send(topic, 0, 50);
        Graph graph = sheets.graph();
        ImportJob job = sheets.job(graph, source(topic, false, JSON), SUM, false, Schedule.LIVE);
        assertThat(job.onlyNew()).isTrue();
        ImportRun run = sheets.running.start(graph, job.id(), false);
        until(() -> total(graph) == sum(50));
        send(topic, 50, 300);
        until(() -> total(graph) == sum(300));

        streams.stop();
        send(topic, 300, 400);
        streams.start();
        until(() -> total(graph) == sum(400));
        assertThat(sheets.runs.findById(run.id()).orElseThrow().status()).isEqualTo(Status.RUNNING);
        assertThatThrownBy(() -> sheets.running.start(graph, job.id(), false))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("đang chạy");
        assertThatThrownBy(() -> sheets.imports.delete(graph, job.id()))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("dừng trước");

        sheets.running.stop(graph, job.id());
        assertThat(sheets.await(run.id()).status()).isEqualTo(Status.STOPPED);
        assertThat(jobs.findById(job.id()).orElseThrow().enabled()).isFalse();
        send(topic, 400, 500);
        ImportRun second = sheets.running.start(graph, job.id(), false);
        until(() -> total(graph) == sum(500));
        // Lần chạy cũ có thể kịp đọc thêm vài tin trước khi dừng hẳn, nhưng cộng lại thì vừa đủ.
        until(() -> rows(run) + rows(second) == 500);
        sheets.running.stop(graph, job.id());
        sheets.await(second.id());
    }

    @Test
    @DisplayName("ING-4: mất Kafka thì báo và tự thử lại; lỗi mà thử lại cũng vô ích thì dừng hẳn")
    void liveProblems() throws Exception {
        String topic = topic();
        Graph graph = sheets.graph();
        Datasource gone = sheets.source(
                Source.Type.KAFKA, new KafkaSource.Config("localhost:1", topic, false, false, null, null, JSON), null);
        ImportJob waiting = sheets.job(graph, gone, SUM, false, Schedule.LIVE);
        ImportRun run = sheets.running.start(graph, waiting.id(), false);
        until(() -> sheets.runs.findById(run.id()).orElseThrow().message() != null);
        assertThat(sheets.runs.findById(run.id()).orElseThrow()).satisfies(now -> {
            assertThat(now.status()).isEqualTo(Status.RUNNING);
            assertThat(now.message())
                    .contains("Không đọc được Kafka ở localhost:1")
                    .contains("chờ để thử lại");
        });
        sheets.running.stop(graph, waiting.id());

        ImportJob wrong = sheets.job(graph, source("khong-co-" + topic, false, JSON), SUM, false, Schedule.LIVE);
        ImportRun failed =
                sheets.await(sheets.running.start(graph, wrong.id(), false).id());
        assertThat(failed.status()).isEqualTo(Status.FAILED);
        assertThat(failed.message()).contains("không có topic");
        assertThat(jobs.findById(wrong.id()).orElseThrow().enabled()).isFalse();
    }

    @Test
    @DisplayName("ING-4: chỉ lấy tin mới; tin Kafka đã xóa trước khi kịp đọc thì được "
            + "báo là dòng hỏng chứ không lẳng lặng bỏ qua")
    void lostMessages() throws Exception {
        String topic = topic();
        send(topic, 0, 100);
        Graph graph = sheets.graph();
        ImportJob job = sheets.job(graph, source(topic, true, JSON), SUM, true, Schedule.MANUAL);
        assertThat(sheets.succeed(graph, job).rowsRead()).isZero();
        send(topic, 100, 200);
        Map<TopicPartition, RecordsToDelete> old = new HashMap<>();
        try (RowReaderPeek peek = new RowReaderPeek(topic)) {
            peek.ends().forEach((partition, end) -> old.put(partition, RecordsToDelete.beforeOffset(end)));
        }
        admin.deleteRecords(old).all().get();
        send(topic, 200, 210);
        ImportRun run = sheets.succeed(graph, job);
        assertThat(run.rowsFailed()).isBetween(1L, 3L);
        assertThat(ErrorFile.read(sheets.errors.of(run.id()), 10))
                .allMatch(sourceRow ->
                        sourceRow.values().get(ErrorFile.PROBLEM).toString().contains("Kafka đã xóa các tin"));
        assertThat(total(graph)).isEqualTo(sum(210) - sum(200));
    }

    @Test
    @DisplayName("ING-2: tin viết kiểu CSV phải khai báo cột; địa chỉ Kafka phải đúng dạng và được phép")
    void configs() throws Exception {
        String topic = topic();
        producer.send(new ProducerRecord<>(topic, "x;5")).get();
        Format csv = new Format(Format.Kind.CSV, null, ";", true, false, List.of("mã", "tiền"));
        assertThat(sheets.datasources
                        .preview(source(topic, false, csv))
                        .rows()
                        .getFirst()
                        .values())
                .containsEntry("mã", "x")
                .containsEntry("tiền", "5");
        assertThatThrownBy(() -> source(topic, false, new Format(Format.Kind.CSV, null, ";", true, false, null)))
                .hasMessageContaining("tên các cột");
        for (Map.Entry<String, String> wrong : Map.of(
                        "localhost",
                        "dạng máy:cổng",
                        "10.0.0.5:9092",
                        "chưa được phép nối tới 10.0.0.5:9092",
                        "localhost:9092,kafka.noi-bo:9092",
                        "kafka.noi-bo:9092")
                .entrySet()) {
            KafkaSource.Config config = new KafkaSource.Config(wrong.getKey(), topic, false, false, null, null, JSON);
            assertThatThrownBy(() -> sheets.source(Source.Type.KAFKA, config, null))
                    .hasMessageContaining(wrong.getValue());
        }
    }

    /** Hỏi Kafka số của tin cuối cùng ở từng partition. */
    private record RowReaderPeek(String topic) implements AutoCloseable {
        Map<TopicPartition, Long> ends() throws Exception {
            Map<TopicPartition, OffsetSpec> asked = new HashMap<>();
            for (int i = 0; i < 3; i++) {
                asked.put(new TopicPartition(topic, i), OffsetSpec.latest());
            }
            Map<TopicPartition, Long> ends = new HashMap<>();
            admin.listOffsets(asked).all().get().forEach((partition, offset) -> ends.put(partition, offset.offset()));
            return ends;
        }

        @Override
        public void close() {}
    }
}
