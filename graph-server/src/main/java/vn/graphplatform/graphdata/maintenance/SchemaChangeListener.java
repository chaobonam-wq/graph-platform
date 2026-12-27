package vn.graphplatform.graphdata.maintenance;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.graphdata.maintenance.SchemaJob.Target;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.event.IndexAdded;
import vn.graphplatform.schema.event.IndexRemoved;
import vn.graphplatform.schema.event.LabelRemoved;
import vn.graphplatform.schema.event.OlapCleared;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.task.api.BackgroundTasks;

/** Khi schema đổi thì dữ liệu có sẵn phải đổi theo. Việc này chạy ở nền, mỗi thay đổi một tác vụ hệ thống. */
@Component
class SchemaChangeListener {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final BackgroundTasks tasks;

    SchemaChangeListener(GraphCatalog graphs, SchemaCatalog schemas, BackgroundTasks tasks) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.tasks = tasks;
    }

    @EventListener
    void onIndexAdded(IndexAdded event) {
        submit(
                event.graph(),
                event.again() ? IndexBuildJob.REBUILD : IndexBuildJob.BUILD,
                (event.again() ? "Dựng lại chỉ mục " : "Dựng chỉ mục ")
                        + event.index().name(),
                event.label(),
                event.index());
    }

    @EventListener
    void onIndexRemoved(IndexRemoved event) {
        submit(
                event.graph(),
                IndexCleanupJob.TYPE,
                "Dọn chỉ mục " + event.index().name(),
                event.label(),
                event.index());
    }

    @EventListener
    void onLabelRemoved(LabelRemoved event) {
        submit(
                event.graph(),
                LabelCleanupJob.TYPE,
                "Dọn dữ liệu loại " + event.label().name(),
                event.label(),
                null);
    }

    @EventListener
    void onOlapCleared(OlapCleared event) {
        tasks.submitSystem(
                event.graph(),
                OlapCleanupJob.TYPE,
                "Xóa giá trị của thuộc tính " + event.key().name(),
                new OlapCleanupJob.Cleared(event.key().id()));
    }

    /**
     * ID tự sinh có phần đầu là thời gian. Đồng hồ máy này chậm hơn máy chính trước thì phải đi tiếp từ chỗ máy kia.
     */
    @EventListener
    void onLeadershipTaken(LeadershipTaken event) {
        Ids.after(event.latest());
        resumeCleanups();
    }

    /** Việc dọn từng bị lỗi, ví dụ vì hết ổ đĩa, thì được thử lại mỗi lần khởi động. */
    private void resumeCleanups() {
        for (Graph graph : graphs.all()) {
            if (tasks.busy(graph)) {
                continue;
            }
            Schema schema = schemas.of(graph);
            for (Label label : schema.everyLabel()) {
                if (label.status() == Status.DELETING) {
                    onLabelRemoved(new LabelRemoved(graph, label));
                } else {
                    label.propertyIndexes().stream()
                            .filter(index -> index.status() == Status.DELETING)
                            .forEach(index -> onIndexRemoved(new IndexRemoved(graph, label, index)));
                }
            }
        }
    }

    private void submit(Graph graph, String type, String name, Label label, Index index) {
        tasks.submitSystem(graph, type, name, Target.of(label, index));
    }
}
