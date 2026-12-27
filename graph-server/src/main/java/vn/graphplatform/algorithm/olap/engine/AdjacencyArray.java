package vn.graphplatform.algorithm.olap.engine;

import java.util.Arrays;

/**
 * Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh {@code v} nằm liền nhau
 * trong {@code to}, từ {@code start[v]} tới ngay trước {@code start[v + 1]}.
 *
 * @param weight trọng số của từng cạnh, cùng vị trí với {@code to}; null nếu không cần
 */
public record AdjacencyArray(int[] start, int[] to, double[] weight) {
    /**
     * Xếp {@code count} cạnh đi từ {@code from} tới {@code to} theo đỉnh xuất phát, giữ nguyên thứ tự trong mỗi đỉnh.
     */
    public static AdjacencyArray of(int vertices, int count, int[] from, int[] to, double[] weight) {
        int[] start = new int[vertices + 1];
        for (int i = 0; i < count; i++) {
            start[from[i] + 1]++;
        }
        for (int v = 0; v < vertices; v++) {
            start[v + 1] += start[v];
        }
        int[] next = Arrays.copyOf(start, vertices);
        int[] sorted = new int[count];
        double[] weights = weight == null ? null : new double[count];
        for (int i = 0; i < count; i++) {
            int at = next[from[i]]++;
            sorted[at] = to[i];
            if (weights != null) {
                weights[at] = weight[i];
            }
        }
        return new AdjacencyArray(start, sorted, weights);
    }

    public int size() {
        return start.length - 1;
    }

    public int degree(int vertex) {
        return start[vertex + 1] - start[vertex];
    }

    /** Hàng xóm của cả hai bên gộp lại. */
    AdjacencyArray and(AdjacencyArray other) {
        int[] begin = new int[start.length];
        int[] all = new int[to.length + other.to.length];
        double[] weights = weight == null ? null : new double[all.length];
        for (int v = 0; v < size(); v++) {
            int at = begin[v];
            System.arraycopy(to, start[v], all, at, degree(v));
            System.arraycopy(other.to, other.start[v], all, at + degree(v), other.degree(v));
            if (weights != null) {
                System.arraycopy(weight, start[v], weights, at, degree(v));
                System.arraycopy(other.weight, other.start[v], weights, at + degree(v), other.degree(v));
            }
            begin[v + 1] = at + degree(v) + other.degree(v);
        }
        return new AdjacencyArray(begin, all, weights);
    }

    /** Mỗi hàng xóm chỉ còn một lần, xếp tăng dần, bỏ cạnh nối đỉnh với chính nó. */
    public AdjacencyArray distinct() {
        int[] begin = new int[start.length];
        int[] kept = to.clone();
        int at = 0;
        for (int v = 0; v < size(); v++) {
            Arrays.sort(kept, start[v], start[v + 1]);
            int last = -1;
            for (int i = start[v]; i < start[v + 1]; i++) {
                if (kept[i] == last || kept[i] == v) {
                    continue;
                }
                last = kept[i];
                kept[at++] = last;
            }
            begin[v + 1] = at;
        }
        return new AdjacencyArray(begin, Arrays.copyOf(kept, at), null);
    }
}
