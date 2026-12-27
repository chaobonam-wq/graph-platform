package vn.graphplatform.algorithm.olap.engine;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.schema.model.Values;

/** Cả đồ thị trong bộ nhớ. Đỉnh được đánh số từ 0 theo thứ tự trong kho, nên lần nào nạp cũng được cùng số. */
public final class InMemoryGraph {
    private final Object[] ids;
    private final Map<Object, Integer> numbers;
    /** Cạnh đi ra từ mỗi đỉnh. */
    public final AdjacencyArray out;
    /** Cạnh đi vào mỗi đỉnh. */
    public final AdjacencyArray in;
    /** Với từng điều kiện đã hỏi lúc nạp: những đỉnh thỏa điều kiện đó. */
    public final List<BitSet> marked;

    private AdjacencyArray both;
    private AdjacencyArray simple;

    InMemoryGraph(
            Object[] ids, Map<Object, Integer> numbers, AdjacencyArray out, AdjacencyArray in, List<BitSet> marked) {
        this.ids = ids;
        this.numbers = numbers;
        this.out = out;
        this.in = in;
        this.marked = marked;
    }

    public int size() {
        return ids.length;
    }

    public Object id(int vertex) {
        return ids[vertex];
    }

    /** ID viết thành chữ, để làm tên nhóm. */
    String name(int vertex) {
        return Values.show(ids[vertex]).toString();
    }

    /** Số thứ tự của đỉnh mà người dùng ghi ở ô {@code field}. */
    int find(String field, Object id) {
        return LimitedGraphSession.meanings(id)
                .filter(numbers::containsKey)
                .map(numbers::get)
                .findFirst()
                .orElseThrow(() -> missing("Không có đỉnh '%s' ở '%s'", id, field));
    }

    public AdjacencyArray links(Direction direction) {
        return switch (direction) {
            case OUT -> out;
            case IN -> in;
            case BOTH -> both();
        };
    }

    /** Hàng xóm ở cả hai chiều. Hai đỉnh nối nhau bằng nhiều cạnh thì xuất hiện nhiều lần. */
    public AdjacencyArray both() {
        if (both == null) {
            both = out.and(in);
        }
        return both;
    }

    /** Hàng xóm ở cả hai chiều, mỗi đỉnh một lần, xếp tăng dần, không gồm chính nó. */
    public AdjacencyArray simple() {
        if (simple == null) {
            simple = both().distinct();
        }
        return simple;
    }
}
