package vn.graphplatform.algorithm.olap.engine;

/**
 * Gộp các đỉnh nối nhau thành nhóm (Union-Find). Mỗi đỉnh nhớ một đỉnh khác cùng nhóm, lần theo tới cuối thì ra đỉnh
 * đại diện của nhóm.
 */
public final class UnionFind {
    private UnionFind() {}

    /**
     * Nhóm của từng đỉnh, không xét chiều cạnh. Nhóm mang số của đỉnh nhỏ nhất trong đó.
     *
     * @param within chỉ gộp hai đỉnh có cùng giá trị ở đây; null là gộp mọi đỉnh nối nhau
     */
    public static int[] connected(AlgorithmRun algorithmRun, AdjacencyArray links, int[] within) {
        int[] parent = new int[links.size()];
        for (int v = 0; v < parent.length; v++) {
            parent[v] = v;
        }
        for (int v = 0; v < parent.length; v++) {
            if (v % 4096 == 0) {
                algorithmRun.progress(v, parent.length);
            }
            for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
                int other = links.to()[i];
                if (within == null || within[v] == within[other]) {
                    int a = root(parent, v);
                    int b = root(parent, other);
                    parent[Math.max(a, b)] = Math.min(a, b);
                }
            }
        }
        for (int v = 0; v < parent.length; v++) {
            parent[v] = root(parent, v);
        }
        return parent;
    }

    /** Đỉnh đại diện của nhóm. Lần đi qua thì rút ngắn đường luôn, để lần sau đi nhanh hơn. */
    public static int root(int[] parent, int vertex) {
        int at = vertex;
        while (parent[at] != at) {
            parent[at] = parent[parent[at]];
            at = parent[at];
        }
        return at;
    }
}
