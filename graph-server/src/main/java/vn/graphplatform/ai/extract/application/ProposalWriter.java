package vn.graphplatform.ai.extract.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.graphplatform.ai.extract.domain.ProposalItem;
import vn.graphplatform.ai.extract.domain.ProposalValidator;
import vn.graphplatform.ai.extract.persistence.ProposalItemRepository;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphDataService;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/**
 * Ghi những mục đã được duyệt vào đồ thị, bằng quyền của người duyệt. Đỉnh trước, cạnh sau.
 *
 * <p>Đồ thị nằm ở RocksDB, việc duyệt nằm ở SQL, không chung một giao dịch được. Mỗi lượt vì vậy có ba bước: cất vào
 * SQL ID sắp dùng, ghi đồ thị bằng đúng những ID đó, rồi cất vào SQL là đã xong. Máy tắt ở bước nào thì duyệt lại cũng
 * ra đúng một đỉnh cho mỗi mục, vì ghi lại bằng ID cũ là gặp lại chính đỉnh cũ.
 */
@Component
class ProposalWriter {
    /** Số mục trong một lượt. Ứng dụng tắt giữa chừng thì nhiều nhất ngần này mục phải duyệt lại. */
    private static final int TOGETHER = 50;

    private record Outcome(long item, String elementId, String problem) {}

    private final GraphDataService data;
    private final PermissionService permissions;
    private final SchemaCatalog schemas;
    private final ProposalItemRepository repository;

    ProposalWriter(
            GraphDataService data,
            PermissionService permissions,
            SchemaCatalog schemas,
            ProposalItemRepository repository) {
        this.data = data;
        this.permissions = permissions;
        this.schemas = schemas;
        this.repository = repository;
    }

    /**
     * Mỗi mục được hay không là việc riêng của nó: một mục lỗi không làm hỏng những mục khác.
     *
     * @param items mọi mục của đề xuất, theo số hiệu; được cập nhật theo kết quả
     * @param chosen những mục cần ghi, đỉnh đứng trước
     * @return những mục chưa ghi được, kèm lý do ở {@code problem}
     */
    List<ProposalItem> write(Graph graph, Map<Long, ProposalItem> items, List<ProposalItem> chosen) {
        Access access = permissions.on(graph.space(), graph.name());
        List<ProposalItem> failed = new ArrayList<>();
        for (int from = 0; from < chosen.size(); from += TOGETHER) {
            List<ProposalItem> batch =
                    reserve(graph, items, chosen.subList(from, Math.min(from + TOGETHER, chosen.size())));
            // Giao dịch đụng người khác thì được chạy lại từ đầu, nên kết quả chỉ được mang ra bằng giá trị trả về.
            List<Outcome> outcomes = data.write(graph, editor -> {
                editor.keepIds();
                ProposalValidator state = new ProposalValidator(editor, access, items);
                return batch.stream().map(item -> write(editor, state, item)).toList();
            });
            repository.saveAll(outcomes.stream()
                    .map(outcome -> {
                        ProposalItem item = items.get(outcome.item());
                        ProposalItem now = outcome.problem() == null
                                ? item.accepted(outcome.elementId())
                                : item.failed(outcome.problem());
                        items.put(now.id(), now);
                        if (outcome.problem() != null) {
                            failed.add(now);
                        }
                        return now;
                    })
                    .toList());
        }
        return failed;
    }

    /**
     * Cấp ID cho những đỉnh tự sinh ID và cất vào SQL trước khi đụng tới đồ thị. Mục đã được cấp từ lần trước thì giữ
     * nguyên.
     */
    private List<ProposalItem> reserve(Graph graph, Map<Long, ProposalItem> items, List<ProposalItem> batch) {
        Schema schema = schemas.of(graph);
        Set<String> automatic = schema.vertexLabels().stream()
                .filter(label -> label.idStrategy() == IdStrategy.AUTOMATIC)
                .map(VertexLabel::name)
                .collect(Collectors.toSet());
        List<ProposalItem> reserved = batch.stream()
                .filter(item -> item.isVertex() && item.elementId() == null && automatic.contains(item.label()))
                .map(item -> item.reserved(String.valueOf(Ids.next())))
                .toList();
        if (reserved.isEmpty()) {
            return batch;
        }
        repository.saveAll(reserved);
        reserved.forEach(item -> items.put(item.id(), item));
        return batch.stream().map(item -> items.get(item.id())).toList();
    }

    private static Outcome write(GraphWriteSession editor, ProposalValidator state, ProposalItem item) {
        String[] id = new String[1];
        String problem = editor.attempt(() -> id[0] = put(editor, state.of(item), item));
        return new Outcome(item.id(), id[0], problem);
    }

    /** Trả về ID trong đồ thị. Đã có sẵn thì chỉ thêm những thuộc tính còn thiếu, không đè lên điều đang có. */
    private static String put(GraphWriteSession editor, ProposalValidator.Result now, ProposalItem item) {
        check(now.problem() == null, "%s", now.problem());
        Map<String, Object> values = new LinkedHashMap<>(now.values());
        Element old = null;
        if (now.existing() != null) {
            if (item.isVertex()) {
                editor.holdVertex(now.id());
                old = editor.vertex(now.id());
            } else {
                editor.holdEdge((EdgeId) now.id());
                old = editor.edge((EdgeId) now.id());
            }
        }
        if (old != null) {
            values.keySet().removeAll(old.properties().keySet());
            if (!values.isEmpty() && item.isVertex()) {
                editor.updateVertex(now.id(), values);
            }
            if (!values.isEmpty() && !item.isVertex()) {
                editor.updateEdge((EdgeId) now.id(), values);
            }
            return text(now.id());
        }
        if (!item.isVertex()) {
            EdgeId id = (EdgeId) now.id();
            return editor.addEdge(item.label(), id.source(), id.target(), values)
                    .id()
                    .toString();
        }
        boolean primary = editor.schema().vertexLabel(item.label()).idStrategy() == IdStrategy.PRIMARY_KEY;
        return text(editor.addVertex(item.label(), primary ? null : now.id(), values, IfExists.FAIL)
                .id());
    }

    private static String text(Object id) {
        return String.valueOf(Values.show(id));
    }
}
