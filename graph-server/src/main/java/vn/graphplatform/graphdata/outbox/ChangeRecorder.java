package vn.graphplatform.graphdata.outbox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.graphdata.api.GraphChangeReader.Action;
import vn.graphplatform.graphdata.api.GraphChangeReader.Change;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.storage.StoredElement;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.store.session.StoreTransaction;

/** Nhớ những đỉnh, cạnh mà một giao dịch đã đổi, để cuối giao dịch cất vào {@link OutboxEntry}. */
public final class ChangeRecorder {
    /** @param last nội dung cuối cùng còn thấy được, là nội dung cũ nếu đã bị xóa */
    private record Step(boolean existed, boolean exists, Element last) {}

    private final boolean full;
    private final List<Step> steps = new ArrayList<>();

    /** @param full có kèm thuộc tính không */
    public ChangeRecorder(boolean full) {
        this.full = full;
    }

    /** Cho một phần khác của cùng giao dịch, xem {@link GraphWriteSession#together}. */
    public ChangeRecorder another() {
        return new ChangeRecorder(full);
    }

    public void add(StoredElement old, StoredElement now) {
        steps.add(new Step(old != null, now != null, (now == null ? old : now).element()));
    }

    public int size() {
        return steps.size();
    }

    /** Bỏ những gì nhớ sau lúc có {@code size} bước, vì phần đó của giao dịch vừa bị bỏ. */
    public void back(int size) {
        steps.subList(size, steps.size()).clear();
    }

    public void finish(StoreTransaction tx) {
        // Một câu truy vấn có thể tạo đỉnh rồi gán từng thuộc tính. Bên ngoài chỉ cần biết trước và sau giao dịch.
        Map<Object, Step> merged = new LinkedHashMap<>();
        for (Step step : steps) {
            merged.merge(
                    step.last().id(), step, (first, last) -> new Step(first.existed(), last.exists(), last.last()));
        }
        OutboxEntry.keep(
                tx,
                merged.values().stream()
                        .filter(step -> step.existed() || step.exists())
                        .map(this::change)
                        .toList());
    }

    private static Action actionOf(Step step) {
        if (!step.exists()) {
            return Action.DELETED;
        }
        return step.existed() ? Action.UPDATED : Action.CREATED;
    }

    private Change change(Step step) {
        Action action = actionOf(step);
        Map<String, Object> data =
                step.last() instanceof Edge edge ? GraphJson.of(edge) : GraphJson.of((Vertex) step.last());
        if (!full || action == Action.DELETED) {
            data.remove("properties");
        }
        return new Change(
                step.last() instanceof Edge ? "edge" : "vertex",
                action,
                Values.text(step.last().id()),
                data);
    }
}
