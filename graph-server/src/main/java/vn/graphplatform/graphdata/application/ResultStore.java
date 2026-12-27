package vn.graphplatform.graphdata.application;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.olap.ResultRows;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.graphdata.session.ReadSession;
import vn.graphplatform.graphdata.session.WriteSession;
import vn.graphplatform.graphdata.storage.RowScanner;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreReader;

/**
 * Kết quả của những thuật toán tính trên toàn đồ thị. Nằm ngay trong kho của đồ thị để hiện được trên đỉnh như một
 * thuộc tính, tên là dấu {@code ~} rồi tới tên thuật toán.
 */
@Service
public class ResultStore implements AlgorithmResults {
    private static final int BATCH = 2000;

    private final GraphSessions graphs;

    ResultStore(GraphSessions graphs) {
        this.graphs = graphs;
    }

    @Override
    public void save(Graph graph, long id, String name, boolean onVertices, Iterator<Row> rows, LongConsumer done) {
        delete(graph, id, done);
        boolean whole = graphs.reading(graph, ReadSession::whole);
        head(graph, new Head(id, name, onVertices, -1, whole));
        long count = 0;
        while (rows.hasNext()) {
            List<Row> batch = new ArrayList<>(BATCH);
            while (rows.hasNext() && batch.size() < BATCH) {
                batch.add(rows.next());
            }
            long from = count;
            graphs.writing(graph, editor -> writeBatch(editor, id, name, onVertices, batch, from));
            count += batch.size();
            done.accept(count);
        }
        head(graph, new Head(id, name, onVertices, count, whole));
        Map<Boolean, List<Head>> all = heads(graph).stream().collect(Collectors.partitioningBy(ResultStore::isVectors));
        dropOld(graph, all.get(true), 1, done);
        dropOld(graph, all.get(false), KEEP, done);
    }

    /** @param from số thứ tự của dòng đầu tiên trong đợt này */
    private static int writeBatch(
            WriteSession editor, long id, String name, boolean onVertices, List<Row> batch, long from) {
        for (int i = 0; i < batch.size(); i++) {
            Row row = batch.get(i);
            byte[] place = ResultRows.start(ResultRows.ROW, id).whole(from + i).bytes();
            byte[] content =
                    new ByteWriter().value(row.vertex()).value(row.value()).bytes();
            editor.putRow(Table.OLAP, place, content);

            Object value = valueOnVertex(name, onVertices, row, from + i);
            if (value != null) {
                byte[] key = ResultRows.valueKey(id, row.vertex());
                editor.putRow(Table.OLAP, key, new ByteWriter().value(value).bytes());
            }
        }
        return batch.size();
    }

    /**
     * Thứ ghi kèm vào đỉnh để đọc đỉnh là thấy luôn. Vector thì quá dài nên chỉ ghi nó nằm ở dòng nào.
     *
     * @return null nếu kết quả này không gắn với đỉnh
     */
    private static Object valueOnVertex(String name, boolean onVertices, Row row, long rowNumber) {
        if (name.equals(VECTORS) && row.vertex() != null) {
            return rowNumber;
        }
        return onVertices ? row.value() : null;
    }

    /** Vector đã ghi xong. Bản ghi dở thì coi như kết quả thường, rồi cũng bị dọn. */
    private static boolean isVectors(Head head) {
        return head.name().equals(VECTORS) && head.rows() >= 0;
    }

    private void dropOld(Graph graph, List<Head> all, int keep, LongConsumer done) {
        for (Head old : all.subList(0, Math.max(0, all.size() - keep))) {
            delete(graph, old.id(), done);
        }
    }

    @Override
    public Head find(Graph graph, long id) {
        return graphs.reading(graph, view -> ResultRows.completed(view.rows(), id));
    }

    @Override
    public Head vectors(Graph graph) {
        return heads(graph).stream()
                .filter(ResultStore::isVectors)
                .reduce((_, newer) -> newer)
                .orElse(null);
    }

    @Override
    public long position(Graph graph, long id, Object vertex) {
        return graphs.reading(graph, view -> {
            Head head = ResultRows.completed(view.rows(), id);
            if (head == null || !isVectors(head)) {
                return -1L;
            }
            byte[] position = view.rows().get(Table.OLAP, ResultRows.valueKey(id, vertex));
            return position == null ? -1L : (long) new ByteReader(position).value();
        });
    }

    @Override
    public List<Row> rows(Graph graph, long id, long from, int size) {
        return graphs.reading(graph, view -> {
            Head head = ResultRows.completed(view.rows(), id);
            if (head == null || from >= head.rows()) {
                return List.of();
            }
            try (Stream<RowScanner.Entry> entries = RowScanner.scan(
                    view.rows(),
                    Table.OLAP,
                    ResultRows.start(ResultRows.ROW, id).whole(from).bytes(),
                    StoreReader.after(ResultRows.start(ResultRows.ROW, id).bytes()))) {
                return entries.limit(size)
                        .map(entry -> {
                            ByteReader in = new ByteReader(entry.value());
                            return new Row(in.value(), in.value());
                        })
                        .toList();
            }
        });
    }

    @Override
    public void delete(Graph graph, long id) {
        delete(graph, id, count -> {});
    }

    private void delete(Graph graph, long id, LongConsumer done) {
        // Bỏ dòng đầu trước, để từ lúc này không ai thấy kết quả đang bị xóa dở.
        for (byte kind : new byte[] {ResultRows.HEAD, ResultRows.VALUE, ResultRows.ROW}) {
            byte[] prefix = ResultRows.start(kind, id).bytes();
            graphs.batches(graph, Table.OLAP, prefix, StoreReader.after(prefix), done, keys -> removeRows(graph, keys));
        }
    }

    private void removeRows(Graph graph, List<byte[]> keys) {
        graphs.writing(graph, editor -> {
            keys.forEach(key -> editor.removeRow(Table.OLAP, key));
            return null;
        });
    }

    private void head(Graph graph, Head head) {
        graphs.writing(graph, editor -> {
            editor.putRow(
                    Table.OLAP,
                    ResultRows.start(ResultRows.HEAD, head.id()).bytes(),
                    new ByteWriter()
                            .value(head.name())
                            .value(head.onVertices())
                            .value(head.rows())
                            .value(head.whole())
                            .bytes());
            return null;
        });
    }

    private List<Head> heads(Graph graph) {
        return graphs.reading(graph, view -> ResultRows.heads(view.rows()));
    }
}
