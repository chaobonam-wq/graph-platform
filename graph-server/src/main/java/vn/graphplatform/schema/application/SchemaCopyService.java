package vn.graphplatform.schema.application;

import static vn.graphplatform.shared.error.DomainException.conflict;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.catalog.event.GraphCloned;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.api.SchemaCopies;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.persistence.SchemaStorage;
import vn.graphplatform.schema.persistence.SchemaStorage.Stored;

/** Chép nguyên schema, kể cả số hiệu: sang đồ thị khác, vào bản sao lưu, và từ bản sao lưu trở lại. */
@Service
class SchemaCopyService implements SchemaCopies {
    private final SchemaStorage storage;

    SchemaCopyService(SchemaStorage storage) {
        this.storage = storage;
    }

    @Override
    public String export(Graph graph) {
        return SchemaStorage.write(loadSettled(graph));
    }

    @Transactional
    @Override
    public void restore(Graph graph, String exported) {
        Stored copy = SchemaStorage.read(exported);
        // Đọc thử trước, để bản hỏng không kịp thay bản đang dùng.
        copy.toSchema(graph.version());
        storage.replaceAll(graph.id(), copy);
    }

    @EventListener
    void onGraphCloned(GraphCloned event) {
        storage.insertCopy(event.copy().id(), loadSettled(event.source()));
    }

    /** Schema của đồ thị, với điều kiện không có chỉ mục hay loại nào đang dựng, đang dọn dở. */
    private Stored loadSettled(Graph graph) {
        Stored stored = storage.load(graph.id());
        Schema schema = stored.toSchema(graph.version());
        if (schema.everyLabel().stream().anyMatch(SchemaCopyService::isBusy)) {
            throw conflict("Đồ thị đang dựng hoặc dọn chỉ mục, hãy đợi xong rồi làm lại");
        }
        return stored;
    }

    private static boolean isBusy(Label label) {
        return label.status() == Status.DELETING
                || label.propertyIndexes().stream().anyMatch(SchemaCopyService::isBusy);
    }

    private static boolean isBusy(Index index) {
        return index.status() == Status.CREATING || index.status() == Status.DELETING;
    }
}
