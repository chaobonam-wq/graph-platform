package vn.graphplatform.graphdata.maintenance;

import java.lang.annotation.Target;
import java.util.List;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.task.api.TaskRun;

/** Xóa các dòng của một chỉ mục đã bỏ. */
class IndexCleanupJob extends SchemaJob {
    static final String TYPE = "remove_index";

    private final SchemaCatalog schemas;
    private final DataSweep sweep;

    IndexCleanupJob(GraphCatalog graphs, SchemaCatalog schemas, DataSweep sweep) {
        super(TYPE, graphs);
        this.schemas = schemas;
        this.sweep = sweep;
    }

    @Override
    void run(Graph graph, TaskRun run) {
        long index = run.input(Target.class).index();
        sweep.removeRows(graph, Table.INDEX, ElementCodec.indexPrefix(index, List.of()), run);
        schemas.indexCleaned(graph.id(), index);
    }
}
