package vn.graphplatform.graphdata.outbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.event.GraphCleared;
import vn.graphplatform.catalog.event.GraphReplaced;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.graphdata.api.GraphChangeReader;
import vn.graphplatform.graphdata.api.GraphChangeReader.Action;
import vn.graphplatform.graphdata.api.GraphChangeReader.Change;
import vn.graphplatform.graphdata.api.GraphChangeReader.Row;
import vn.graphplatform.graphdata.storage.CurrentStore;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.KeyRangeScan;

/**
 * Những thay đổi của đồ thị đang chờ gửi cho hệ thống khác (mẫu <i>Transactional Outbox</i>). Chúng được cất vào kho
 * trong chính giao dịch đã đổi đỉnh, cạnh: dữ liệu ghi được thì chắc chắn có tin, không ghi được thì không có. Gửi đi
 * được rồi mới xóa.
 *
 * <p>Mỗi giao dịch là một dòng. Khóa là một số luôn tăng, lấy lúc giao dịch còn giữ lock của mọi thứ nó đổi, nên hai
 * lần đổi cùng một đỉnh luôn nằm đúng thứ tự.
 */
@Component
public class OutboxService implements GraphChangeReader {
    private static final int DELETE_AT_ONCE = 1000;

    private final GraphSettings settings;
    private final GraphStoreAccess storage;
    private final CurrentStore stores;

    OutboxService(GraphSettings settings, GraphStoreAccess storage, CurrentStore stores) {
        this.settings = settings;
        this.storage = storage;
        this.stores = stores;
    }

    @Override
    public void change(Graph graph, Changes changes) {
        if (graph.changes() == Changes.OFF) {
            clear(graph);
        }
        settings.sendChanges(graph, changes);
        stores.useLatestSchema(graph);
        if (changes == Changes.OFF) {
            clear(graph);
        }
    }

    @Override
    public List<Row> first(Graph graph, int most) {
        return stores.of(graph).read(reader -> {
            List<Row> rows = new ArrayList<>();
            int count = 0;
            try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
                while (count < most && keyRangeScan.next()) {
                    OutboxEntry entry = OutboxEntry.read(keyRangeScan.value());
                    rows.add(new Row(keyRangeScan.key(), entry.time(), entry.changes()));
                    count += entry.changes().size();
                }
            }
            return rows;
        });
    }

    @Override
    public void sent(Graph graph, List<Row> rows) {
        delete(stores.of(graph), rows.stream().map(Row::key).toList());
    }

    @Override
    public long waiting(Graph graph) {
        return stores.of(graph).read(reader -> {
            long count = 0;
            try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
                while (keyRangeScan.next()) {
                    count += OutboxEntry.count(keyRangeScan.key());
                }
            }
            return count;
        });
    }

    @EventListener
    void onGraphCleared(GraphCleared event) {
        startOver(event.graph(), Action.CLEARED);
    }

    /** Dữ liệu vừa thay vào mang theo cả những thay đổi chưa gửi ở thời điểm nó được chép ra. */
    @EventListener
    void onGraphReplaced(GraphReplaced event) {
        clear(event.graph());
        startOver(event.graph(), Action.RESTORED);
    }

    /** Kho mới chưa ai ghi vào được, nên tin này chắc chắn đứng trước mọi thay đổi sau đó. */
    private void startOver(Graph graph, Action action) {
        if (graph.changes() == Changes.OFF) {
            return;
        }
        storage.store(graph).write(tx -> {
            OutboxEntry.keep(tx, List.of(new Change("graph", action, graph.name(), Map.of())));
            return null;
        });
    }

    private void clear(Graph graph) {
        GraphStore store = storage.store(graph);
        while (true) {
            List<byte[]> keys = store.read(reader -> {
                List<byte[]> some = new ArrayList<>();
                try (KeyRangeScan keyRangeScan = reader.scan(Table.CHANGE, new byte[0], null)) {
                    while (some.size() < DELETE_AT_ONCE && keyRangeScan.next()) {
                        some.add(keyRangeScan.key());
                    }
                }
                return some;
            });
            if (keys.isEmpty()) {
                return;
            }
            delete(store, keys);
        }
    }

    private static void delete(GraphStore store, List<byte[]> keys) {
        store.write(tx -> {
            keys.forEach(key -> tx.delete(Table.CHANGE, key));
            return null;
        });
    }
}
