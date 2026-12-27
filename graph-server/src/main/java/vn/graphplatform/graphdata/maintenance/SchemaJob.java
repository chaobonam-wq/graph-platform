package vn.graphplatform.graphdata.maintenance;

import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.task.api.TaskHandler;
import vn.graphplatform.task.api.TaskRun;

/**
 * Một tác vụ nền sửa dữ liệu có sẵn cho khớp với một thay đổi của schema. Đồ thị bị xóa trước khi tác vụ chạy thì không
 * còn gì để làm.
 */
abstract class SchemaJob implements TaskHandler {
    /** Loại và chỉ mục cần xử lý, ghi bằng số hiệu vì tên có thể đã đổi chủ khi tác vụ chạy. */
    record Target(boolean edge, long label, long index) {
        static Target of(Label label, Index index) {
            return new Target(label instanceof EdgeLabel, label.id(), index == null ? 0 : index.id());
        }

        Label find(Schema schema) {
            return edge ? schema.edgeLabel(label) : schema.vertexLabel(label);
        }
    }

    private final String type;
    private final GraphCatalog graphs;

    SchemaJob(String type, GraphCatalog graphs) {
        this.type = type;
        this.graphs = graphs;
    }

    abstract void run(Graph graph, TaskRun run);

    @Override
    public final String type() {
        return type;
    }

    @Override
    public final Object run(TaskRun run) {
        graphs.find(run.graphId()).ifPresent(graph -> run(graph, run));
        return null;
    }
}
