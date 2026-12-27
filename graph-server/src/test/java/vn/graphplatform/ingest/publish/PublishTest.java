package vn.graphplatform.ingest.publish;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphChangeReader;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.support.People;

/** Gửi vào một máy chủ Kafka thật chạy ngay trong kiểm thử. */
@AppTest
class PublishTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int PARTITIONS = 3;
    private static EmbeddedKafkaKraftBroker kafka;

    @Autowired
    MockMvc web;

    @Autowired
    People people;

    @Autowired
    GraphCatalog graphs;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    @Autowired
    GraphDataService data;

    @Autowired
    GraphChangeReader outbox;

    @DynamicPropertySource
    static void start(DynamicPropertyRegistry properties) {
        kafka = new EmbeddedKafkaKraftBroker(1, PARTITIONS);
        kafka.brokerProperties(
                Map.of("auto.create.topics.enable", "false", "num.partitions", String.valueOf(PARTITIONS)));
        kafka.afterPropertiesSet();
        properties.add("spring.kafka.bootstrap-servers", kafka::getBrokersAsString);
        properties.add("spring.kafka.producer.properties.max.block.ms", () -> 500);
        properties.add("spring.kafka.producer.properties.request.timeout.ms", () -> 1000);
        properties.add("spring.kafka.producer.properties.delivery.timeout.ms", () -> 2000);
        properties.add("graph.changes.send-every", () -> "50ms");
    }

    @AfterAll
    static void stop() {
        kafka.destroy();
    }

    private Graph graph() {
        people.add("quan.tri", "DEFAULT", null);
        people.add("nguoi.sua", "DEFAULT", "Người sửa");
        Graph graph =
                lifecycle.create("DEFAULT", "k" + UUID.randomUUID().toString().substring(0, 8), null, null);
        schemas.run(graph, """
                schema.propertyKey('số').asInt().create();
                schema.vertexLabel('người').useCustomizeStringId().properties('số').create();
                schema.edgeLabel('quen').link('người', 'người').create();""");
        return graph;
    }

    private void write(Graph graph, String id, int number) {
        CurrentUser.asSystem(() -> data.write(graph, editor -> editor.addVertex("người", id, Map.of("số", number))));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, String name) throws Exception {
        if (body != null) {
            request.contentType("application/json").content(body);
        }
        return web.perform(request.with(people.as(name)));
    }

    private static String address(Graph graph) {
        return "/api/v1.3/graphspaces/DEFAULT/graphs/" + graph.name() + "/changes";
    }

    private static String topic(Graph graph) {
        return "graph-DEFAULT-" + graph.name();
    }

    private static void until(BooleanSupplier done) throws InterruptedException {
        for (int i = 0; !done.getAsBoolean(); i++) {
            assertThat(i).as("chờ quá lâu").isLessThan(1500);
            Thread.sleep(20);
        }
    }

    /** Đọc topic từ đầu cho tới khi đủ số tin. */
    private static List<ConsumerRecord<String, String>> receive(String topic, int count) {
        List<ConsumerRecord<String, String>> all = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(
                Map.of("bootstrap.servers", kafka.getBrokersAsString()),
                new StringDeserializer(),
                new StringDeserializer())) {
            List<TopicPartition> partitions = consumer.partitionsFor(topic).stream()
                    .map(one -> new TopicPartition(topic, one.partition()))
                    .toList();
            consumer.assign(partitions);
            consumer.seekToBeginning(partitions);
            for (int i = 0; i < 100 && all.size() < count; i++) {
                consumer.poll(Duration.ofMillis(100)).forEach(all::add);
            }
            consumer.poll(Duration.ofMillis(200)).forEach(all::add);
        }
        assertThat(all).hasSizeGreaterThanOrEqualTo(count);
        return all;
    }

    @Test
    @DisplayName("ING-10, ING-11: bật lên thì có topic, mỗi lần đổi là một tin CloudEvents, "
            + "tin của cùng một đỉnh tới đúng thứ tự")
    void sends() throws Exception {
        Graph graph = graph();
        send(put(address(graph)), "{\"changes\": \"FULL\"}", "quan.tri")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.topic").value(topic(graph)))
                .andExpect(jsonPath("$.data.changes").value("FULL"));
        for (int i = 0; i < 300; i++) {
            write(graph, "p" + i % 7, i);
        }
        CurrentUser.asSystem(() -> data.write(graph, editor -> editor.addEdge("quen", "p1", "p2", null)));
        until(() -> outbox.waiting(graph) == 0);

        List<ConsumerRecord<String, String>> all = receive(topic(graph), 301);
        assertThat(all).hasSize(301);
        Map<String, Integer> latest = new HashMap<>();
        Map<String, String> last = new HashMap<>();
        Map<String, Integer> where = new HashMap<>();
        HashSet<String> ids = new HashSet<>();
        for (ConsumerRecord<String, String> one : all) {
            JsonNode event = JSON.readTree(one.value());
            assertThat(ids.add(event.get("id").asString())).isTrue();
            assertThat(event.get("specversion").asString()).isEqualTo("1.0");
            assertThat(event.get("source").asString()).isEqualTo("/graphspaces/DEFAULT/graphs/" + graph.name());
            assertThat(new String(one.headers().lastHeader("content-type").value(), StandardCharsets.UTF_8))
                    .startsWith("application/cloudevents+json");
            assertThat(where.merge(one.key(), one.partition(), (a, b) -> a)).isEqualTo(one.partition());
            String sequence = event.get("sequence").asString();
            String previous = last.put(one.key(), sequence);
            assertThat(previous == null || previous.compareTo(sequence) < 0).isTrue();
            if (event.get("type").asString().startsWith("vn.graphplatform.edge.")) {
                assertThat(event.get("data").get("source").asString()).isEqualTo("p1");
                continue;
            }
            int number = event.get("data").get("properties").get("số").asInt();
            Integer before = latest.put(event.get("subject").asString(), number);
            assertThat(event.get("type").asString())
                    .isEqualTo("vn.graphplatform.vertex." + (before == null ? "created" : "updated"));
            assertThat(number).isEqualTo(before == null ? number % 7 : before + 7);
        }
        assertThat(latest).hasSize(7);
        send(get(address(graph)), null, "quan.tri")
                .andExpect(jsonPath("$.data.waiting").value(0))
                .andExpect(jsonPath("$.data.error").isEmpty())
                .andExpect(jsonPath("$.data.sent_at").isNotEmpty())
                .andExpect(jsonPath("$.data.ready").value(true));

        // Báo xóa trắng phải tới mọi phân vùng.
        CurrentUser.asSystem(() -> {
            lifecycle.clear(graph);
            return null;
        });
        until(() -> outbox.waiting(graph) == 0);
        List<ConsumerRecord<String, String>> after = receive(topic(graph), 301 + PARTITIONS);
        assertThat(after).hasSize(301 + PARTITIONS);
        assertThat(after.stream()
                        .filter(one -> one.value().contains("vn.graphplatform.graph.cleared"))
                        .map(ConsumerRecord::partition))
                .containsExactlyInAnyOrder(0, 1, 2);
    }

    @Test
    @DisplayName("ING-11: Kafka không nhận thì thay đổi nằm chờ và lỗi hiện ra; nhận "
            + "lại được thì gửi nốt, không thiếu tin nào")
    void waits() throws Exception {
        Graph graph = graph();
        send(put(address(graph)), "{\"changes\": \"IDS\"}", "quan.tri").andExpect(status().isOk());
        longestMessage(graph, 10);
        for (int i = 0; i < 20; i++) {
            write(graph, "p" + i, i);
        }
        until(() -> error(graph) != null);
        assertThat(outbox.waiting(graph)).isEqualTo(20);
        longestMessage(graph, 1_000_000);
        until(() -> outbox.waiting(graph) == 0);
        assertThat(error(graph)).isNull();
        // Có phân vùng nhận được trước, nên gửi lại cả đợt thì có tin lặp. Tin lặp phải giống hệt tin đầu, kể cả số.
        Map<String, String> bodies = new HashMap<>();
        for (ConsumerRecord<String, String> one : receive(topic(graph), 20)) {
            assertThat(bodies.merge(one.key(), one.value(), (first, again) -> first))
                    .isEqualTo(one.value());
        }
        assertThat(bodies).hasSize(20);
    }

    /** Đặt số này thật nhỏ thì Kafka từ chối mọi tin. */
    private static void longestMessage(Graph graph, int bytes) throws Exception {
        ConfigResource topic = new ConfigResource(ConfigResource.Type.TOPIC, topic(graph));
        AlterConfigOp set = new AlterConfigOp(
                new ConfigEntry("max.message.bytes", String.valueOf(bytes)), AlterConfigOp.OpType.SET);
        try (Admin admin = Admin.create(Map.<String, Object>of("bootstrap.servers", kafka.getBrokersAsString()))) {
            admin.incrementalAlterConfigs(Map.of(topic, List.of(set))).all().get();
            Thread.sleep(300);
        }
    }

    private String error(Graph graph) {
        try {
            JsonNode error = JSON.readTree(send(get(address(graph)), null, "quan.tri")
                            .andReturn()
                            .getResponse()
                            .getContentAsByteArray())
                    .get("data")
                    .get("error");
            return error.isNull() ? null : error.asString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("ING-12: chỉ quản trị không gian bật tắt và xem được; giá trị lạ thì bị từ chối")
    void permissions() throws Exception {
        Graph graph = graph();
        send(get(address(graph)), null, "nguoi.sua").andExpect(status().isForbidden());
        send(put(address(graph)), "{\"changes\": \"FULL\"}", "nguoi.sua").andExpect(status().isForbidden());
        send(put(address(graph)), "{}", "quan.tri")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("OFF, IDS")));
        send(put(address(graph)), "{\"changes\": \"HET\"}", "quan.tri").andExpect(status().isBadRequest());
        assertThat(graphs.get(graph.space(), graph.name()).changes()).isEqualTo(Graph.Changes.OFF);
    }
}
