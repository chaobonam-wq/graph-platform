package vn.graphplatform.graphdata.maintenance;

import java.util.List;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.task.api.TaskRun;

/** Đưa dữ liệu có sẵn vào một chỉ mục mới, hoặc dựng lại một chỉ mục cũ. */
class IndexBuildJob extends SchemaJob {
    static final String BUILD = "create_index";
    static final String REBUILD = "rebuild_index";

    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;

    IndexBuildJob(String type, GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
        super(type, graphs);
        this.schemas = schemas;
        this.data = data;
        this.sweep = sweep;
    }

    @Override
    void run(Graph graph, TaskRun run) {
        Target target = run.input(Target.class);
        Label label = target.find(schemas.of(graph));
        Index index = label == null ? null : label.index(target.index()).orElse(null);
        if (index == null || index.status() != Status.CREATING || label.status() == Status.DELETING) {
            return;
        }
        // Bỏ những gì lần dựng trước để lại, rồi mới quét. Trong lúc quét, ai ghi gì mới thì tự ghi cả vào chỉ mục.
        sweep.removeRows(graph, Table.INDEX, ElementCodec.indexPrefix(index.id(), List.of()), run);
        sweep.eachOf(graph, target, run, keys -> addToIndex(graph, index, target.edge(), keys));
        schemas.indexBuilt(graph.id(), index.id(), true);
    }

    private void addToIndex(Graph graph, Index index, boolean edge, List<byte[]> keys) {
        data.writing(graph, session -> {
            keys.forEach(key -> session.addToIndex(index, edge, key));
            return null;
        });
    }

    @Override
    public void failed(TaskRun run) {
        schemas.indexBuilt(run.graphId(), run.input(Target.class).index(), false);
    }
}
