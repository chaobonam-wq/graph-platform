package vn.graphplatform.algorithm.olap.engine;

import java.util.Arrays;

/** Đi theo chiều rộng: hết các đỉnh cách một bước rồi mới tới các đỉnh cách hai bước. */
public final class BreadthFirstSearch {
    private BreadthFirstSearch() {}

    /**
     * Ghi khoảng cách từ {@code source} vào {@code distance}; đỉnh đã có khoảng cách thì không đi qua nữa.
     *
     * @param most không đi xa hơn chừng này bước
     * @param distance khoảng cách của từng đỉnh, lấy từ {@link #unvisited}
     * @param queue nhận các đỉnh tới được, gần đứng trước
     * @return số đỉnh tới được, tính cả {@code source}
     */
    public static int walk(
            AlgorithmRun algorithmRun, AdjacencyArray links, int source, int most, int[] distance, int[] queue) {
        distance[source] = 0;
        queue[0] = source;
        int count = 1;
        for (int at = 0; at < count; at++) {
            if (at % 4096 == 0) {
                algorithmRun.alive();
            }
            int v = queue[at];
            if (distance[v] == most) {
                break;
            }
            for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
                int next = links.to()[i];
                if (distance[next] < 0) {
                    distance[next] = distance[v] + 1;
                    queue[count++] = next;
                }
            }
        }
        return count;
    }

    /** Chưa tới đỉnh nào: mọi chỗ là -1. */
    public static int[] unvisited(int size) {
        int[] distance = new int[size];
        Arrays.fill(distance, -1);
        return distance;
    }
}
