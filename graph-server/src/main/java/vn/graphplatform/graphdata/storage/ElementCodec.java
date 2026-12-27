package vn.graphplatform.graphdata.storage;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.bytes.ByteWriter;

/**
 * Đổi đỉnh và cạnh thành khóa và giá trị của RocksDB, rồi đổi ngược lại. Mọi hiểu biết về cách xếp byte nằm ở đây.
 *
 * <pre>
 * VERTEX   ID đỉnh                                          → nội dung
 * OUT      ID nguồn, số loại cha, số loại, sắp xếp, ID đích → nội dung
 * IN       ID đích, số loại cha, số loại, sắp xếp, ID nguồn → nội dung
 * LABEL    đỉnh hay cạnh, số loại, khóa ở VERTEX hoặc OUT   → trống
 * INDEX    số chỉ mục, các giá trị, khóa ở VERTEX hoặc OUT  → trống
 * INDEX    số chỉ mục, các giá trị (loại UNIQUE)            → khóa ở VERTEX hoặc OUT
 * EXPIRY   lúc hết hạn, đỉnh hay cạnh, khóa ở VERTEX hoặc OUT → trống
 * </pre>
 */
public final class ElementCodec {
    private static final byte VERTEX = 0;
    private static final byte EDGE = 1;
    private static final byte HAS_EXPIRY = 1;

    private ElementCodec() {}

    public static byte[] vertexKey(Object id) {
        return new ByteWriter().value(id).bytes();
    }

    public static Object vertexId(byte[] vertexKey) {
        return new ByteReader(vertexKey).value();
    }

    public static byte[] outKey(EdgeId id) {
        return edgeKey(id.source(), id, id.target());
    }

    public static byte[] inKey(EdgeId id) {
        return edgeKey(id.target(), id, id.source());
    }

    /** Khóa ở bảng chính: VERTEX với đỉnh, OUT với cạnh. */
    static byte[] key(Element element) {
        return switch (element) {
            case Vertex vertex -> vertexKey(vertex.id());
            case Edge edge -> outKey(edge.id());
        };
    }

    /**
     * Phần đầu khóa của mọi cạnh gắn với một đỉnh. {@code label} là null thì gồm mọi loại; là loại cha thì gồm mọi loại
     * con.
     */
    public static byte[] edgesOf(Object vertex, Schema schema, EdgeLabel label) {
        ByteWriter key = new ByteWriter().value(vertex);
        if (label != null) {
            key.number(schema.parentOf(label));
            if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                key.number(label.id());
            }
        }
        return key.bytes();
    }

    public static byte[] labelPrefix(boolean edge, long label) {
        return new ByteWriter().raw(edge ? EDGE : VERTEX).number(label).bytes();
    }

    static byte[] labelKey(StoredElement stored) {
        return new ByteWriter()
                .raw(labelPrefix(stored.edge(), stored.label().id()))
                .raw(key(stored.element()))
                .bytes();
    }

    /** Khóa ở bảng chính nằm trong một khóa của LABEL. */
    public static byte[] keyInLabel(byte[] key) {
        return new ByteReader(key, 5).rest();
    }

    public static byte[] indexPrefix(long index, List<?> values) {
        ByteWriter key = new ByteWriter().number(index);
        values.forEach(key::value);
        return key.bytes();
    }

    /** Khóa ở bảng chính nằm trong một khóa của INDEX có {@code fields} giá trị. */
    public static byte[] keyInIndex(byte[] key, int fields) {
        ByteReader in = new ByteReader(key, 4);
        for (int i = 0; i < fields; i++) {
            in.value();
        }
        return in.rest();
    }

    static byte[] expiryKey(StoredElement stored) {
        return new ByteWriter()
                .whole(stored.expiry())
                .raw(stored.edge() ? EDGE : VERTEX)
                .raw(key(stored.element()))
                .bytes();
    }

    /** Điểm ngay sau mọi khóa của EXPIRY hết hạn không muộn hơn {@code time}. */
    public static byte[] expiredBy(long time) {
        return new ByteWriter().whole(time + 1).bytes();
    }

    public static boolean edgeInExpiry(byte[] key) {
        return key[8] == EDGE;
    }

    public static byte[] keyInExpiry(byte[] key) {
        return new ByteReader(key, 9).rest();
    }

    static byte[] content(Schema schema, StoredElement stored) {
        ByteWriter out = new ByteWriter();
        if (stored.expiry() == 0) {
            out.raw((byte) 0);
        } else {
            out.raw(HAS_EXPIRY).whole(stored.expiry());
        }
        out.number(stored.label().id());
        stored.element()
                .properties()
                .forEach((name, value) -> out.number(schema.property(name).id()).value(value));
        return out.bytes();
    }

    /** Đỉnh nằm ở {@code key}, hoặc null nếu loại của nó không còn. */
    public static StoredElement vertex(Schema schema, byte[] key, byte[] content) {
        ByteReader in = new ByteReader(content);
        long expiry = in.raw() == HAS_EXPIRY ? in.whole() : 0;
        VertexLabel label = schema.vertexLabel(in.number());
        if (label == null) {
            return null;
        }
        return new StoredElement(
                new Vertex(vertexId(key), label.name(), new LazyProperties(schema, label, in)), label, expiry);
    }

    /** Cạnh nằm ở {@code key} của bảng OUT, hoặc của bảng IN nếu {@code incoming}. Null nếu loại của nó không còn. */
    public static StoredElement edge(Schema schema, byte[] key, byte[] content, boolean incoming) {
        ByteReader from = new ByteReader(key);
        Object near = from.value();
        long parent = from.number();
        EdgeLabel label = schema.edgeLabel(from.number());
        if (label == null) {
            return null;
        }
        List<Object> sort = new ArrayList<>();
        for (int i = 0; i < label.sortKeys().size(); i++) {
            sort.add(from.value());
        }
        Object far = from.value();
        EdgeId id = new EdgeId(incoming ? far : near, parent, label.id(), sort, incoming ? near : far);
        ByteReader in = new ByteReader(content);
        long expiry = in.raw() == HAS_EXPIRY ? in.whole() : 0;
        in.number();
        return new StoredElement(
                new Edge(
                        id,
                        label.name(),
                        label.sourceLabel(),
                        label.targetLabel(),
                        new LazyProperties(schema, label, in)),
                label,
                expiry);
    }

    private static byte[] edgeKey(Object near, EdgeId id, Object far) {
        ByteWriter key = new ByteWriter().value(near).number(id.parent()).number(id.label());
        id.sortKeys().forEach(key::value);
        return key.value(far).bytes();
    }
}
