package vn.graphplatform.ai.extract.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import vn.graphplatform.ai.extract.domain.Proposal;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.extract.domain.ProposalMerger;
import vn.graphplatform.ai.extract.domain.ProposalValidator;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/** Người dùng xem từng mục của đề xuất, sửa lại, rồi nhận hoặc loại. */
@Service
public class ProposalReviewService {
    /** Người duyệt làm gì với các mục đã chọn. */
    public enum Decision {
        ACCEPT,
        REJECT,
        /** Loại nhầm thì đưa lại về chỗ chờ duyệt. */
        RESTORE
    }

    /** @param failed những mục chưa ghi được, kèm lý do */
    public record Decided(int changed, List<ProposalItem> failed) {}

    /** Một mục, kèm tình trạng của nó so với đồ thị lúc này. */
    public record Entry(ProposalItem item, boolean exists, String problem) {}

    private final ProposalService service;
    private final ProposalItemRepository items;
    private final ProposalWriter writer;
    private final SchemaCatalog schemas;
    private final GraphDataService data;
    private final PermissionService permissions;
    /** Hai người cùng duyệt một đề xuất thì người sau chờ, nếu không đỉnh tự sinh ID sẽ bị ghi hai lần. */
    private final ReentrantLock[] turns =
            Stream.generate(ReentrantLock::new).limit(64).toArray(ReentrantLock[]::new);

    ProposalReviewService(
            ProposalService service,
            ProposalItemRepository items,
            ProposalWriter writer,
            SchemaCatalog schemas,
            GraphDataService data,
            PermissionService permissions) {
        this.service = service;
        this.items = items;
        this.writer = writer;
        this.schemas = schemas;
        this.data = data;
        this.permissions = permissions;
    }

    public List<Entry> entries(Graph graph, Proposal proposal) {
        Map<Long, ProposalItem> all = load(proposal);
        return data.read(graph, view -> {
            ProposalValidator check = new ProposalValidator(view, permissions.on(graph.space(), graph.name()), all);
            return all.values().stream().map(item -> entry(item, check)).toList();
        });
    }

    private static Entry entry(ProposalItem item, ProposalValidator check) {
        if (!item.pending()) {
            return new Entry(item, item.status() == ProposalItem.Status.ACCEPTED, null);
        }
        ProposalValidator.Result result = check.of(item);
        return new Entry(item, result.existing() != null, result.problem() != null ? result.problem() : item.problem());
    }

    private Map<Long, ProposalItem> load(Proposal proposal) {
        Map<Long, ProposalItem> all = new LinkedHashMap<>();
        items.findByProposalIdOrderById(proposal.id()).forEach(item -> all.put(item.id(), item));
        return all;
    }

    /** @param chosen null là mọi mục đang chờ; khi nhận thì trừ những mục chưa ghi được */
    public Decided decide(Graph graph, long id, Decision decision, List<Long> chosen) {
        check(decision != null, "Chưa chọn nhận hay loại");
        Proposal proposal = service.get(graph, id);
        ReentrantLock turn = turns[Math.floorMod(id, turns.length)];
        turn.lock();
        try {
            Map<Long, ProposalItem> all = load(proposal);
            ProposalItem.Status from =
                    decision == Decision.RESTORE ? ProposalItem.Status.REJECTED : ProposalItem.Status.PENDING;
            Set<Long> wanted = chosen == null ? all.keySet() : new HashSet<>(chosen);
            List<ProposalItem> picked = all.values().stream()
                    .filter(item -> wanted.contains(item.id()) && item.status() == from)
                    .toList();
            return decision == Decision.ACCEPT
                    ? accept(graph, all, picked, chosen == null)
                    : reject(all, picked, decision == Decision.REJECT);
        } finally {
            turn.unlock();
        }
    }

    private Decided accept(Graph graph, Map<Long, ProposalItem> all, List<ProposalItem> picked, boolean skipProblems) {
        List<ProposalItem> fine = data.read(graph, view -> {
            ProposalValidator check = new ProposalValidator(view, permissions.on(graph.space(), graph.name()), all);
            return picked.stream()
                    .filter(item -> check.of(item).problem() == null)
                    .toList();
        });
        List<ProposalItem> ready = skipProblems ? fine : picked;
        // Nhận một cạnh thì nhận luôn hai đỉnh của nó. Cạnh còn thiếu thì chưa ghi, nên hai đỉnh cũng phải đợi.
        Stream<ProposalItem> ends = fine.stream()
                .filter(item -> !item.isVertex())
                .flatMap(item -> Stream.of(item.sourceItem(), item.targetItem()))
                .map(all::get)
                .filter(end -> end != null && end.pending());
        List<ProposalItem> order = Stream.of(
                        ready.stream().filter(ProposalItem::isVertex),
                        ends,
                        ready.stream().filter(item -> !item.isVertex()))
                .flatMap(part -> part)
                .distinct()
                .toList();
        List<ProposalItem> failed = writer.write(graph, all, order);
        return new Decided(order.size() - failed.size(), failed);
    }

    /** Loại một đỉnh thì những cạnh nối với nó cũng không ghi được nữa, nên loại luôn. */
    private Decided reject(Map<Long, ProposalItem> all, List<ProposalItem> picked, boolean reject) {
        Set<Long> ids = new HashSet<>(picked.stream().map(ProposalItem::id).toList());
        List<ProposalItem> changed = all.values().stream()
                .filter(item -> ids.contains(item.id())
                        || reject
                                && item.pending()
                                && !item.isVertex()
                                && (ids.contains(item.sourceItem()) || ids.contains(item.targetItem())))
                .map(item -> item.rejected(reject))
                .toList();
        items.saveAll(changed);
        return new Decided(changed.size(), List.of());
    }

    /** Sửa một mục đang chờ duyệt. */
    public ProposalItem edit(Graph graph, long id, long itemId, String name, Map<String, Object> values) {
        Proposal proposal = service.get(graph, id);
        ReentrantLock turn = turns[Math.floorMod(id, turns.length)];
        turn.lock();
        try {
            ProposalItem item = items.findById(itemId)
                    .filter(found -> found.proposalId() == proposal.id())
                    .orElseThrow(() -> missing("Không có mục %d", itemId));
            check(item.pending(), "Mục này đã được duyệt nên không sửa được nữa");
            Map<String, Object> kept = new LinkedHashMap<>(values == null ? Map.of() : values);
            Schema schema = schemas.seen(graph);
            Label label = item.isVertex() ? schema.vertexLabel(item.label()) : schema.edgeLabel(item.label());
            kept.replaceAll((field, value) -> label.property(field)
                    .filter(_ -> value != null)
                    .map(property -> ProposalMerger.shown(property, value))
                    .orElse(value));
            kept.values().removeIf(Objects::isNull);
            String title = "";
            if (label instanceof VertexLabel vertex) {
                String chosen = name == null || name.isBlank() ? item.name() : name;
                title = ProposalMerger.title(vertex, chosen, kept);
            }
            return items.save(item.with(title, kept));
        } finally {
            turn.unlock();
        }
    }
}
