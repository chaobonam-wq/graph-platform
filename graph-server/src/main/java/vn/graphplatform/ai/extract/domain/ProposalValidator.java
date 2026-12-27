package vn.graphplatform.ai.extract.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.graphdata.api.GraphReadSession;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.text.WordTokenizer;

/**
 * So từng mục đề xuất với schema và dữ liệu lúc này: ghi được chưa, và đã có sẵn trong đồ thị chưa. Dùng cả khi cho
 * người duyệt xem lẫn khi ghi, nên hai chỗ không bao giờ nói khác nhau.
 */
public final class ProposalValidator {
    /**
     * @param id ID trong đồ thị; null nếu chưa biết, vì đỉnh loại này tới lúc ghi mới được cấp ID
     * @param values thuộc tính đã đúng kiểu
     * @param existing đỉnh hoặc cạnh đã có mang ID này, null nếu chưa có
     * @param problem vì sao chưa ghi được, null nếu ghi được
     */
    public record Result(Object id, Map<String, Object> values, Element existing, String problem) {}

    private final GraphReadSession view;
    private final Access access;
    private final Map<Long, ProposalItem> items;
    private final Map<Long, Result> known = new HashMap<>();

    /** @param items mọi mục của đề xuất, theo số hiệu */
    public ProposalValidator(GraphReadSession view, Access access, Map<Long, ProposalItem> items) {
        this.view = view;
        this.access = access;
        this.items = items;
    }

    public Result of(ProposalItem item) {
        Result old = known.get(item.id());
        if (old != null) {
            return old;
        }
        Result result;
        try {
            result = item.isVertex() ? vertex(item) : edge(item);
        } catch (DomainException e) {
            result = new Result(null, Map.of(), null, e.getMessage());
        }
        known.put(item.id(), result);
        return result;
    }

    private Result vertex(ProposalItem item) {
        VertexLabel label = view.schema().vertexLabel(item.label());
        if (item.status() == ProposalItem.Status.ACCEPTED) {
            Object id = Ids.parse(label, item.elementId());
            return new Result(id, Map.of(), view.vertex(id), null);
        }
        check(access.vertex(Action.WRITE, label.name()), "Bạn không có quyền ghi loại '%s'", label.name());
        Map<String, Object> values = values(label, item);
        Object id = switch (label.idStrategy()) {
            case AUTOMATIC -> item.elementId() == null ? null : Ids.parse(label, item.elementId());
            case PRIMARY_KEY -> {
                List<String> missing = label.primaryKeys().stream()
                        .filter(key -> !values.containsKey(key))
                        .toList();
                if (!missing.isEmpty() && label.nameField().map(values::get).isPresent()) {
                    throw bad(
                            "Đồ thị chưa có '%s', hoặc có nhiều hơn một. Bấm Sửa rồi điền %s để nói rõ là ai",
                            item.name(), String.join(", ", missing));
                }
                check(missing.isEmpty(), "Còn thiếu: %s", String.join(", ", missing));
                yield Ids.primary(label, values);
            }
            case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> Ids.parse(label, item.name());
        };
        Vertex existing = id == null ? null : view.vertex(id);
        if (existing != null && !existing.label().equals(label.name())) {
            throw bad("ID '%s' đã thuộc về một đỉnh loại '%s'", id, existing.label());
        }
        if (existing != null) {
            label.nameField()
                    .ifPresent(field ->
                            checkSame(values.get(field), existing.properties().get(field)));
        }
        checkComplete(label, values, existing);
        return new Result(id, values, existing, null);
    }

    /** Mã có rồi mà tên khác hẳn thì là người khác. Ghi vào sẽ trộn hai người làm một. */
    private static void checkSame(Object name, Object known) {
        if (name == null || known == null) {
            return;
        }
        Set<String> here = WordTokenizer.of(String.valueOf(name));
        Set<String> there = WordTokenizer.of(String.valueOf(known));
        check(
                here.containsAll(there) || there.containsAll(here),
                "Mã này trong đồ thị là của '%s', không phải '%s'. Bấm Sửa rồi điền mã khác",
                known,
                name);
    }

    private Result edge(ProposalItem item) {
        EdgeLabel label = view.schema().edgeLabel(item.label());
        if (item.status() == ProposalItem.Status.ACCEPTED) {
            return new Result(EdgeId.parse(item.elementId(), view.schema()), Map.of(), null, null);
        }
        check(
                access.edge(Action.WRITE, label.name(), label.parentLabel()),
                "Bạn không có quyền ghi loại '%s'",
                label.name());
        Optional<Object> source = end(item.sourceItem());
        Optional<Object> target = end(item.targetItem());
        Map<String, Object> values = values(label, item);
        List<String> missing = label.sortKeys().stream()
                .filter(key -> !values.containsKey(key))
                .toList();
        check(missing.isEmpty(), "Còn thiếu: %s", String.join(", ", missing));
        EdgeId id = source.isEmpty() || target.isEmpty()
                ? null
                : new EdgeId(
                        source.get(),
                        view.schema().parentOf(label),
                        label.id(),
                        label.sortKeys().stream().map(values::get).toList(),
                        target.get());
        Element existing = id == null ? null : view.edge(id);
        checkComplete(label, values, existing);
        return new Result(id, values, existing, null);
    }

    /** ID của đỉnh ở một đầu cạnh, rỗng nếu đỉnh đó chưa được cấp ID. */
    private Optional<Object> end(Long item) {
        ProposalItem end = items.get(item);
        if (end == null) {
            throw bad("Đỉnh ở đầu cạnh không còn trong đề xuất");
        }
        check(end.status() != ProposalItem.Status.REJECTED, "Đỉnh '%s' ở đầu cạnh đã bị loại", end.name());
        Result result = of(end);
        check(result.problem() == null, "Đỉnh '%s' ở đầu cạnh chưa ghi được: %s", end.name(), result.problem());
        check(end.pending() || result.existing() != null, "Đỉnh '%s' ở đầu cạnh không còn trong đồ thị", end.name());
        return Optional.ofNullable(result.id());
    }

    /** Mọi chỗ sai được báo cùng lúc, để người duyệt sửa một lần là xong. */
    private static Map<String, Object> values(Label label, ProposalItem item) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        item.values().forEach((name, raw) -> {
            Optional<Property> property = label.property(name);
            if (property.isEmpty()) {
                problems.add("loại '%s' không có thuộc tính '%s'".formatted(label.name(), name));
                return;
            }
            try {
                Object value = Values.parse(property.get(), raw);
                if (value != null) {
                    values.put(name, value);
                }
            } catch (DomainException e) {
                problems.add(e.getMessage());
            }
        });
        check(problems.isEmpty(), "%s", String.join("; ", problems));
        return values;
    }

    /** Đỉnh hoặc cạnh đã có sẵn thì những thuộc tính bắt buộc cũng đã có, không cần văn bản nói lại. */
    private static void checkComplete(Label label, Map<String, Object> values, Element existing) {
        String missing = label.properties().stream()
                .filter(property -> !property.nullable()
                        && !values.containsKey(property.name())
                        && (existing == null || !existing.properties().containsKey(property.name())))
                .map(Property::name)
                .collect(Collectors.joining(", "));
        check(missing.isEmpty(), "Còn thiếu: %s", missing);
    }
}
