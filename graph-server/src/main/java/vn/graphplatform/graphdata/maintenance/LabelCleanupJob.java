package vn.graphplatform.graphdata.maintenance;

import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.task.api.TaskRun;

/** Xóa mọi đỉnh hoặc cạnh của một loại đã bỏ. */
class LabelCleanupJob extends SchemaJob {
    static final String TYPE = "remove_schema";

    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;

    LabelCleanupJob(GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
        super(TYPE, graphs);
        this.schemas = schemas;
        this.data = data;
        this.sweep = sweep;
    }

    @Override
    void run(Graph graph, TaskRun run) {
        Target target = run.input(Target.class);
        Label label = target.find(schemas.of(graph));
        if (label == null || label.status() != Status.DELETING) {
            return;
        }
        sweep.eachOf(graph, target, run, keys -> {
            if (target.edge()) {
                data.writing(graph, session -> {
                    keys.forEach(session::removeEdgeAt);
                    return null;
                });
            } else {
                for (byte[] key : keys) {
                    run.progress(0);
                    data.removeVertex(graph, ElementCodec.vertexId(key));
                }
            }
        });
        schemas.labelCleaned(graph.id(), label);
    }
}
