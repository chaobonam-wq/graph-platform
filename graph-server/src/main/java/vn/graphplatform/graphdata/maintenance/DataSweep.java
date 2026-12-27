package vn.graphplatform.graphdata.maintenance;

import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.maintenance.SchemaJob.Target;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.storage.CurrentStore;
import vn.graphplatform.graphdata.storage.ElementCodec;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;
import vn.graphplatform.task.api.TaskRun;

/** Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được. */
@Component
class DataSweep {
    private final GraphSessions data;
    private final CurrentStore stores;

    DataSweep(GraphSessions data, CurrentStore stores) {
        this.data = data;
        this.stores = stores;
    }

    /** Đưa cho {@code work} khóa của mọi đỉnh hoặc cạnh thuộc một loại. */
    void eachOf(Graph graph, Target target, TaskRun run, Consumer<List<byte[]>> work) {
        byte[] prefix = ElementCodec.labelPrefix(target.edge(), target.label());
        long total = Math.max(1, stores.of(graph).estimate(Table.LABEL));
        stores.useLatestSchema(graph);
        data.batches(
                graph,
                Table.LABEL,
                prefix,
                StoreReader.after(prefix),
                done -> run.progress((int) (100 * done / total)),
                keys -> work.accept(keys.stream().map(ElementCodec::keyInLabel).toList()));
    }

    /** Xóa mọi dòng có khóa bắt đầu như vậy. */
    void removeRows(Graph graph, Table table, byte[] prefix, TaskRun run) {
        stores.useLatestSchema(graph);
        data.batches(
                graph,
                table,
                prefix,
                StoreReader.after(prefix),
                done -> run.progress(0),
                keys -> removeRows(graph, table, keys));
    }

    private void removeRows(Graph graph, Table table, List<byte[]> keys) {
        data.writing(graph, session -> {
            keys.forEach(key -> session.removeRow(table, key));
            return null;
        });
    }
}
