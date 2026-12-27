package vn.graphplatform.graphdata.session;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.graphdata.outbox.ChangeRecorder;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.graphdata.write.EdgeWriter;
import vn.graphplatform.graphdata.write.VertexWriter;
import vn.graphplatform.graphdata.write.WriteContext;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/**
 * Đọc và sửa một đồ thị trong một giao dịch. Chỉ dùng được bên trong {@link GraphDataService#write}. Như
 * {@link ReadSession}, lớp này chỉ là mặt tiền: việc ghi nằm ở các lớp trong thư mục {@code write}.
 */
public final class WriteSession extends ReadSession implements GraphWriteSession {
    private final StoreTransaction tx;
    private final WriteContext write;
    private final VertexWriter vertices;
    private final EdgeWriter edges;
    /** Null là không ai cần biết đồ thị này đổi gì. */
    private final ChangeRecorder recorder;

    WriteSession(StoreTransaction tx, ReadContext context, ChangeRecorder recorder) {
        super(context);
        this.tx = tx;
        this.recorder = recorder;
        this.write = WriteContext.of(tx, context, recorder);
        this.vertices = new VertexWriter(write);
        this.edges = new EdgeWriter(write);
    }

    /** Gọi ở cuối giao dịch, trước khi chốt. */
    void finish() {
        write.properties().requireComplete();
        if (recorder != null) {
            recorder.finish(tx);
        }
    }

    @Override
    public void completeLater() {
        write.properties().completeLater();
    }

    @Override
    public void keepIds() {
        vertices.keepIds();
    }

    @Override
    public Vertex addVertex(String label, Object id, Map<String, ?> values) {
        return addVertex(label, id, values, IfExists.REPLACE);
    }

    @Override
    public Vertex addVertex(String label, Object id, Map<String, ?> values, IfExists rule) {
        return vertices.add(label, id, values, rule);
    }

    @Override
    public void holdVertex(Object id) {
        write.locks().vertex(id);
    }

    @Override
    public void holdEdge(EdgeId id) {
        write.locks().edge(id);
    }

    @Override
    public Vertex updateVertex(Object id, Map<String, ?> changes) {
        return vertices.update(id, changes);
    }

    @Override
    public Vertex writeOlap(Object id, Map<String, ?> values) {
        return vertices.writeOlap(id, values);
    }

    @Override
    public Vertex mergeVertex(String label, Object id, Map<String, ?> values, Map<String, Merge> rules) {
        return vertices.merge(label, id, values, rules);
    }

    @Override
    public boolean removeVertex(Object id) {
        return vertices.remove(id);
    }

    @Override
    public Edge addEdge(String label, Object source, Object target, Map<String, ?> values) {
        return addEdge(label, source, target, values, IfExists.REPLACE);
    }

    @Override
    public Edge addEdge(String label, Object source, Object target, Map<String, ?> values, IfExists rule) {
        return edges.add(label, source, target, values, rule);
    }

    @Override
    public Edge updateEdge(EdgeId id, Map<String, ?> changes) {
        return edges.update(id, changes);
    }

    @Override
    public Edge mergeEdge(String label, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules) {
        return edges.merge(label, source, target, values, rules);
    }

    @Override
    public boolean removeEdge(EdgeId id) {
        return edges.remove(id);
    }

    @Override
    public String attempt(Runnable work) {
        tx.mark();
        int recorded = recorder == null ? 0 : recorder.size();
        try {
            work.run();
            return null;
        } catch (DomainException e) {
            if (e.code() == ErrorCode.ACCESS_DENIED) {
                throw e;
            }
            tx.back();
            if (recorder != null) {
                recorder.back(recorded);
            }
            write.ends().forgetAll();
            return e.getMessage();
        }
    }

    @Override
    public <P, T> List<T> together(List<P> pieces, BiFunction<GraphWriteSession, P, T> work) {
        return tx.together(pieces, (part, piece) -> {
            WriteSession session = new WriteSession(
                    part,
                    ReadContext.of(part, context.full(), context.access(), false),
                    recorder == null ? null : recorder.another());
            T result = work.apply(session, piece);
            session.finish();
            return result;
        });
    }

    @Override
    public String holdNote(String name) {
        byte[] content = tx.lock(Table.NOTE, name.getBytes(StandardCharsets.UTF_8));
        return content == null ? null : new String(content, StandardCharsets.UTF_8);
    }

    @Override
    public void note(String name, String content) {
        tx.put(Table.NOTE, name.getBytes(StandardCharsets.UTF_8), content.getBytes(StandardCharsets.UTF_8));
    }

    /** Cạnh ở khóa này của bảng OUT, xóa kể cả khi loại của nó đang bị dọn. */
    public void removeEdgeAt(byte[] outKey) {
        write.rows().removeEdge(outKey);
    }

    /** Xóa trước một đợt cạnh của một đỉnh sắp bị xóa. */
    int removeEdgesBefore(Object id, int limit) {
        return vertices.removeEdgesBefore(id, limit);
    }

    public boolean removeExpiredEdge(byte[] outKey) {
        return edges.removeExpired(outKey);
    }

    public boolean removeExpiredVertex(Object id) {
        return vertices.removeExpired(id);
    }

    /** Đưa một đỉnh hoặc cạnh có sẵn vào chỉ mục đang dựng. */
    public void addToIndex(Index index, boolean edge, byte[] key) {
        write.rows().addToIndex(index, edge, key);
    }

    public void putRow(Table table, byte[] key, byte[] value) {
        tx.put(table, key, value);
    }

    public void removeRow(Table table, byte[] key) {
        tx.delete(table, key);
    }
}
