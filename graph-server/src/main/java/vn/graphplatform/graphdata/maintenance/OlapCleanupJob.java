package vn.graphplatform.graphdata.maintenance;

import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.olap.OlapProperties;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.task.api.TaskRun;

/** Xóa giá trị của một thuộc tính OLAP ở mọi đỉnh. */
class OlapCleanupJob extends SchemaJob {
    static final String TYPE = "olap_property_key_clear";

    record Cleared(long property) {}

    private final DataSweep sweep;

    OlapCleanupJob(GraphCatalog graphs, DataSweep sweep) {
        super(TYPE, graphs);
        this.sweep = sweep;
    }

    @Override
    void run(Graph graph, TaskRun run) {
        long property = run.input(Cleared.class).property();
        // Bỏ chỉ mục trước, để từ lúc này không ai tìm ra một phần của những giá trị đang bị xóa.
        sweep.removeRows(graph, Table.INDEX, OlapProperties.indexPrefix(property), run);
        sweep.removeRows(graph, Table.OLAP, OlapProperties.prefix(property), run);
    }
}
