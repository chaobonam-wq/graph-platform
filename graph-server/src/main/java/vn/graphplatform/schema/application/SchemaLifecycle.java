package vn.graphplatform.schema.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.event.GraphCleared;
import vn.graphplatform.catalog.event.GraphCreated;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.event.SpaceDeleted;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.persistence.SchemaStorage;

/**
 * Schema sinh ra và mất đi cùng đồ thị. Các hàm ở đây do miền {@code catalog} gọi tới qua sự kiện, chạy ngay trong giao
 * dịch đang tạo hoặc xóa đồ thị: một bên hỏng thì cả hai cùng quay lại.
 */
@Component
class SchemaLifecycle {
    private final SchemaService schemas;
    private final SchemaTemplateService templates;
    private final SchemaReader reader;
    private final SchemaStorage storage;

    SchemaLifecycle(
            SchemaService schemas, SchemaTemplateService templates, SchemaReader reader, SchemaStorage storage) {
        this.schemas = schemas;
        this.templates = templates;
        this.reader = reader;
        this.storage = storage;
    }

    @EventListener
    void onGraphCreated(GraphCreated event) {
        Graph graph = event.graph();
        storage.create(graph.id());
        if (event.template() != null) {
            schemas.run(graph, templates.get(graph.space(), event.template()).script());
        }
    }

    @EventListener
    void onGraphCleared(GraphCleared event) {
        storage.clear(event.graph().id());
    }

    @EventListener
    void onGraphDeleted(GraphDeleted event) {
        storage.delete(event.graph().id());
        reader.forget(event.graph().id());
    }

    @EventListener
    void onSpaceDeleted(SpaceDeleted event) {
        templates.deleteBySpace(event.space());
    }
}
