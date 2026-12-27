package vn.graphplatform.algorithm.olap.centrality;

import java.util.Arrays;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;
import vn.graphplatform.algorithm.olap.engine.BreadthFirstSearch;

/**
 * Đếm có bao nhiêu đường ngắn nhất đi qua từng đỉnh (thuật toán Brandes). Mỗi luồng giữ một bộ đếm riêng để dùng lại
 * các mảng, làm xong mới cộng {@link #sum} của mọi luồng.
 */
final class ShortestPathCounter {
    private final AlgorithmRun algorithmRun;
    private final AdjacencyArray links;
    private final boolean shares;
    private final boolean endpoints;

    /** Tổng của từng đỉnh, cộng dồn qua mọi đỉnh xuất phát. */
    final double[] sum;

    private final int[] distance;
    /** Các đỉnh theo thứ tự gặp, gần trước xa sau. */
    private final int[] queue;
    /** Từ đỉnh xuất phát có mấy đường ngắn nhất tới đỉnh này. */
    private final double[] ways;
    /** Phần của những đường đi qua đỉnh này rồi đi tiếp. */
    private final double[] passing;

    /**
     * @param shares giữa hai đỉnh có k đường ngắn nhất thì mỗi đường chỉ tính một phần k; false là tính mỗi đường một
     * @param endpoints tính cả hai đầu của đường
     */
    ShortestPathCounter(AlgorithmRun algorithmRun, AdjacencyArray links, boolean shares, boolean endpoints) {
        this.algorithmRun = algorithmRun;
        this.links = links;
        this.shares = shares;
        this.endpoints = endpoints;
        this.sum = new double[links.size()];
        this.distance = new int[links.size()];
        this.queue = new int[links.size()];
        this.ways = new double[links.size()];
        this.passing = new double[links.size()];
    }

    /** Cộng thêm mọi đường ngắn nhất bắt đầu từ đỉnh này. */
    void addPathsFrom(int source) {
        Arrays.fill(distance, -1);
        int count = BreadthFirstSearch.walk(algorithmRun, links, source, Integer.MAX_VALUE, distance, queue);
        countWays(source, count);
        for (int i = count - 1; i >= 0; i--) {
            addPassing(queue[i], source);
        }
        if (endpoints) {
            sum[source] += count - 1;
        }
    }

    /** Đi từ gần ra xa: số đường tới một đỉnh bằng tổng số đường tới những đỉnh đứng ngay trước nó. */
    private void countWays(int source, int count) {
        for (int i = 0; i < count; i++) {
            ways[queue[i]] = 0;
            passing[queue[i]] = 0;
        }
        ways[source] = 1;
        for (int i = 0; i < count; i++) {
            int v = queue[i];
            for (int j = links.start()[v]; j < links.start()[v + 1]; j++) {
                int next = links.to()[j];
                if (distance[next] == distance[v] + 1) {
                    ways[next] += ways[v];
                }
            }
        }
    }

    /** Đi từ xa về gần: mọi đỉnh đứng sau {@code v} đã tính xong rồi mới tính {@code v}. */
    private void addPassing(int v, int source) {
        for (int j = links.start()[v]; j < links.start()[v + 1]; j++) {
            int next = links.to()[j];
            if (distance[next] == distance[v] + 1) {
                passing[v] += (shares ? ways[v] / ways[next] : 1) * (1 + passing[next]);
            }
        }
        if (v != source) {
            sum[v] += passing[v] * (shares ? 1 : ways[v]) + (endpoints ? 1 : 0);
        }
    }
}
