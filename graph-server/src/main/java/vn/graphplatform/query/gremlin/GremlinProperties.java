package vn.graphplatform.query.gremlin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.apache.tinkerpop.gremlin.structure.Property;
import org.apache.tinkerpop.gremlin.structure.Vertex;
import org.apache.tinkerpop.gremlin.structure.VertexProperty;
import org.apache.tinkerpop.gremlin.structure.util.ElementHelper;

/** Thuộc tính theo cách nhìn của TinkerPop. */
final class GremlinProperties {
    private GremlinProperties() {}

    /**
     * Có đọc thuộc tính này không; không nêu tên nào thì đọc hết. Kết quả thuật toán có tên bắt đầu bằng ~ cũng đọc
     * được.
     */
    static boolean wanted(String key, String... keys) {
        return keys == null || keys.length == 0 || Arrays.asList(keys).contains(key);
    }

    record OfEdge<V>(GremlinEdge element, String key, V value) implements Property<V> {
        @Override
        public boolean isPresent() {
            return true;
        }

        @Override
        public void remove() {
            element.property(key, null);
        }

        @Override
        public boolean equals(Object other) {
            return ElementHelper.areEqual(this, other);
        }

        @Override
        public int hashCode() {
            return ElementHelper.hashCode(this);
        }
    }

    /** @param index vị trí trong danh sách, nếu thuộc tính có nhiều giá trị */
    record OfVertex<V>(GremlinVertex owner, String key, V value, int index) implements VertexProperty<V> {
        @Override
        public Vertex element() {
            return owner;
        }

        @Override
        public Object id() {
            return owner.id() + ">" + key + ">" + index;
        }

        @Override
        public boolean isPresent() {
            return true;
        }

        @Override
        public void remove() {
            Object now = owner.data().properties().get(key);
            Object left = null;
            if (now instanceof List<?> items) {
                List<Object> others = new ArrayList<>(items);
                others.remove(GremlinGraph.stored(value));
                if (!others.isEmpty()) {
                    left = others;
                }
            }
            ((GremlinGraph) owner.graph()).data.editor().updateVertex(owner.id(), Collections.singletonMap(key, left));
        }

        @Override
        public <U> Property<U> property(String key, U value) {
            throw VertexProperty.Exceptions.metaPropertiesNotSupported();
        }

        @Override
        public <U> Iterator<Property<U>> properties(String... keys) {
            return Collections.emptyIterator();
        }

        @Override
        public boolean equals(Object other) {
            return ElementHelper.areEqual(this, other);
        }

        @Override
        public int hashCode() {
            return ElementHelper.hashCode((org.apache.tinkerpop.gremlin.structure.Element) this);
        }
    }
}
