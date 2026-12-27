package vn.graphplatform.ai.extract.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.ai.extract.application.ProposalReviewService.Decision;
import vn.graphplatform.ai.extract.domain.ExtractionResult;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.support.AppTest;

/**
 * Đồ thị nằm ở RocksDB, còn việc duyệt nằm ở SQL. Hai nơi không chung giao dịch, nên phải chịu được việc máy tắt ở
 * giữa.
 */
@AppTest
class ProposalWriterTest {
    /** 60 ghi chú và 60 cạnh, thành ba lượt ghi. */
    private static final int NOTES = 60;
    /**
     * Hai lượt đầu có đỉnh nên mỗi lượt lưu hai lần: giữ chỗ ID rồi đánh dấu đã ghi. Lượt cuối chỉ còn cạnh nên lưu một
     * lần.
     */
    private static final int SAVES = 5;

    @Autowired
    ExtractionService extraction;

    @Autowired
    ProposalReviewService review;

    @Autowired
    ProposalItemRepository items;

    @Autowired
    GraphDataService data;

    @Autowired
    PermissionService permissions;

    @Autowired
    GraphLifecycle lifecycle;

    @Autowired
    SchemaCatalog schemas;

    /** Đồ thị có sẵn An, và một đề xuất toàn những ghi chú về An. Ghi chú là loại đỉnh tự sinh ID. */
    private Graph graph() {
        Graph graph = lifecycle.create(
                "DEFAULT", "gc" + UUID.randomUUID().toString().replace("-", "").substring(0, 12), null, null);
        schemas.run(graph, """
                schema.propertyKey('tên').asText().create(); schema.propertyKey('nội_dung').asText().create(); schema.propertyKey('thêm').asText().create();
                schema.vertexLabel('người').properties('tên').primaryKeys('tên').create();
                schema.vertexLabel('ghi_chú').useAutomaticId().properties('nội_dung', 'thêm').nullableKeys('thêm').create();
                schema.edgeLabel('nói_về').link('ghi_chú', 'người').create();
                """);
        data.write(graph, editor -> editor.addVertex("người", null, Map.of("tên", "An")));
        return graph;
    }

    private Proposal propose(Graph graph) {
        List<ExtractionResult.Entity> entities = Stream.concat(
                        Stream.of(new ExtractionResult.Entity(
                                "người", "An", List.of(new ExtractionResult.Value("tên", "An")), null)),
                        IntStream.range(0, NOTES)
                                .mapToObj(i -> new ExtractionResult.Entity(
                                        "ghi_chú",
                                        "chú " + i,
                                        List.of(new ExtractionResult.Value("nội_dung", "chú " + i)),
                                        null)))
                .toList();
        List<ExtractionResult.Relation> relations = IntStream.range(0, NOTES)
                .mapToObj(i -> new ExtractionResult.Relation("nói_về", "chú " + i, "An", List.of(), null))
                .toList();
        return extraction.propose(graph, "Ghi chú", new ExtractionResult(entities, relations));
    }

    private Map<Long, ProposalItem> load(Proposal proposal) {
        Map<Long, ProposalItem> all = new LinkedHashMap<>();
        items.findByProposalIdOrderById(proposal.id()).forEach(item -> all.put(item.id(), item));
        return all;
    }

    /** Duyệt hết, nhưng máy tắt đúng lúc sắp lưu vào SQL lần thứ {@code save}. Trả về false nếu xong trước lúc đó. */
    private boolean crash(Graph graph, Proposal proposal, int save) {
        int[] saves = new int[1];
        ProposalItemRepository dying = (ProposalItemRepository) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {ProposalItemRepository.class}, (_, method, args) -> {
                    if (method.getName().equals("saveAll") && ++saves[0] == save) {
                        throw new IllegalStateException("Máy tắt");
                    }
                    try {
                        return method.invoke(items, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        Map<Long, ProposalItem> all = load(proposal);
        List<ProposalItem> order = Stream.concat(
                        all.values().stream().filter(ProposalItem::isVertex),
                        all.values().stream().filter(item -> !item.isVertex()))
                .filter(ProposalItem::pending)
                .toList();
        try {
            new ProposalWriter(data, permissions, schemas, dying).write(graph, all, order);
            return false;
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private void assertWhole(Graph graph, Proposal proposal) {
        List<String> notes = data.read(
                graph,
                view -> view.vertices(Search.label("ghi_chú"))
                        .map(note -> (String) note.properties().get("nội_dung"))
                        .toList());
        assertThat(notes)
                .as("mỗi ghi chú đúng một đỉnh")
                .containsExactlyInAnyOrderElementsOf(
                        IntStream.range(0, NOTES).mapToObj(i -> "chú " + i).toList());
        assertThat(data.<Long>read(
                        graph,
                        view -> view.edges(Search.all())
                                .map(edge -> edge.source())
                                .distinct()
                                .count()))
                .isEqualTo(NOTES);
        assertThat(data.<Long>read(graph, view -> view.edges(Search.all()).count()))
                .isEqualTo(NOTES);
        assertThat(load(proposal).values())
                .allMatch(item -> item.status() == ProposalItem.Status.ACCEPTED
                        && item.elementId() != null
                        && item.problem() == null);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, SAVES})
    @DisplayName("AI-3: máy tắt giữa lúc ghi đồ thị và lưu việc duyệt, thì duyệt lại không sinh ra đỉnh trùng")
    void survivesCrash(int save) {
        Graph graph = graph();
        Proposal proposal = propose(graph);
        assertThat(crash(graph, proposal, save))
                .as("phải có sự cố ở lần lưu %d", save)
                .isTrue();
        assertThat(review.decide(graph, proposal.id(), Decision.ACCEPT, null).failed())
                .isEmpty();
        assertWhole(graph, proposal);
    }

    @Test
    @DisplayName("AI-3: bài kiểm thử ở trên đã thử đủ mọi lần lưu, không còn lần nào khác")
    void everySaveIsTried() {
        Graph graph = graph();
        Proposal proposal = propose(graph);
        assertThat(crash(graph, proposal, SAVES + 1)).isFalse();
        assertWhole(graph, proposal);
    }

    @Test
    @DisplayName("AI-3: máy tắt nhiều lần liên tiếp, giữa chừng có người sửa mục, vẫn đúng một đỉnh cho mỗi mục")
    void survivesManyCrashes() {
        Graph graph = graph();
        Proposal proposal = propose(graph);
        for (int time = 1; time <= 3; time++) {
            assertThat(crash(graph, proposal, 2))
                    .as("phải có sự cố lần %d", time)
                    .isTrue();
        }
        ProposalItem edited = load(proposal).values().stream()
                .filter(item -> item.pending() && item.label().equals("ghi_chú"))
                .findFirst()
                .orElseThrow();
        review.edit(
                graph,
                proposal.id(),
                edited.id(),
                edited.name(),
                Map.of("nội_dung", edited.values().get("nội_dung"), "thêm", "đã xem"));
        assertThat(review.decide(graph, proposal.id(), Decision.ACCEPT, null).failed())
                .isEmpty();
        assertWhole(graph, proposal);
    }
}
