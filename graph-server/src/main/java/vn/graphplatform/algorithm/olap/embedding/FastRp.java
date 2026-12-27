package vn.graphplatform.algorithm.olap.embedding;

import java.util.Arrays;
import java.util.SplittableRandom;
import vn.graphplatform.algorithm.olap.engine.AlgorithmRun;

/**
 * FastRP (Fast Random Projection): mỗi đỉnh nhận một dấu riêng ngẫu nhiên, rồi vector của một đỉnh là tổng các dấu của
 * những đỉnh quanh nó, gần thì nhiều, xa thì ít. Hai đỉnh quanh mình có cùng những đỉnh khác thì được tổng gần như
 * nhau, dù không nối với nhau.
 *
 * <p>Ở đây mỗi đỉnh và chủ của nó coi như đứng cùng một chỗ, xem {@link TypedGraph}. Nhờ vậy hai người cùng gọi tới một
 * người chỉ cách người đó một bước, thay vì phải đi qua hai số điện thoại.
 */
final class FastRp {
    /** Đi mấy bước, và mỗi bước đáng bao nhiêu. */
    private static final double[] STEPS = {1, 1, 0.5};

    private static final int SIZE = EmbeddingLayout.RELATIONS;
    /** Dấu riêng của một đỉnh là chừng này số 1 hoặc -1 nằm rải rác, còn lại là 0. */
    private static final int MARKS = 8;

    /**
     * Hàng xóm của mọi đỉnh, như {@link vn.graphplatform.algorithm.olap.engine.AdjacencyArray}, nhưng mỗi hàng xóm chỉ
     * có một ô.
     *
     * @param times nối với hàng xóm đó bao nhiêu lần
     */
    private record Near(int[] start, int[] to, int[] times) {
        int degree(int vertex) {
            return start[vertex + 1] - start[vertex];
        }
    }

    @FunctionalInterface
    private interface Pair {
        void of(int one, int other);
    }

    private FastRp() {}

    /** Vector của từng đỉnh. */
    static byte[][] of(AlgorithmRun algorithmRun, TypedGraph graph) {
        Near near = near(graph);
        int size = graph.size();
        byte[][][] steps = new byte[STEPS.length][size][];
        float[][] lengths = new float[STEPS.length][size];
        for (int step = 0; step < STEPS.length; step++) {
            byte[][] now = steps[step];
            byte[][] before = step == 0 ? null : steps[step - 1];
            float[] length = lengths[step];
            float[] lengthBefore = step == 0 ? null : lengths[step - 1];
            algorithmRun.each(size, vertex -> {
                float[] sum = new float[SIZE];
                for (int i = near.start[vertex]; i < near.start[vertex + 1]; i++) {
                    int other = near.to[i];
                    // Đỉnh mà ai cũng nối tới, như một thành phố lớn, nói lên ít hơn. Nối nhiều lần thì thân hơn, nhưng
                    // không thân gấp bấy nhiêu lần.
                    double weight = Math.log1p(near.times[i]) / Math.sqrt(near.degree(other));
                    if (before == null) {
                        mark(other, (float) weight, sum);
                    } else {
                        add(before[other], (float) (weight / lengthBefore[other]), sum);
                    }
                }
                now[vertex] = pack(sum);
                length[vertex] = length(now[vertex]);
            });
            algorithmRun.progress(step + 1L, STEPS.length + 1L);
        }
        byte[][] all = new byte[size][];
        algorithmRun.each(size, vertex -> {
            float[] sum = new float[SIZE];
            for (int step = 0; step < STEPS.length; step++) {
                add(steps[step][vertex], (float) (STEPS[step] / lengths[step][vertex]), sum);
            }
            all[vertex] = pack(sum);
        });
        return all;
    }

    private static Near near(TypedGraph graph) {
        int size = graph.size();
        int[] start = new int[size + 1];
        pairs(graph, (one, other) -> {
            start[one + 1]++;
            start[other + 1]++;
        });
        for (int v = 0; v < size; v++) {
            start[v + 1] += start[v];
        }
        int[] next = Arrays.copyOf(start, size);
        int[] to = new int[start[size]];
        pairs(graph, (one, other) -> {
            to[next[one]++] = other;
            to[next[other]++] = one;
        });
        int[] times = new int[to.length];
        int at = 0;
        for (int v = 0; v < size; v++) {
            int from = start[v];
            int end = v + 1 < size ? next[v] : to.length;
            Arrays.sort(to, from, end);
            start[v] = at;
            for (int i = from; i < end; i++) {
                if (at == start[v] || to[at - 1] != to[i]) {
                    to[at++] = to[i];
                }
                times[at - 1]++;
            }
        }
        start[size] = at;
        return new Near(start, Arrays.copyOf(to, at), Arrays.copyOf(times, at));
    }

    /** Mọi cặp hàng xóm. Một cạnh nối hai đỉnh, và nối cả chủ của chúng. */
    private static void pairs(TypedGraph graph, Pair pair) {
        for (TypedGraph.Relation relation : graph.relations) {
            for (int edge = 0; edge < relation.size(); edge++) {
                int source = relation.source().vertices()[edge];
                int target = relation.target().vertices()[edge];
                int sourceOwner = graph.owner[source];
                int targetOwner = graph.owner[target];
                pair(source, target, pair);
                if (sourceOwner != target) {
                    pair(sourceOwner, target, pair);
                }
                if (targetOwner != source) {
                    pair(source, targetOwner, pair);
                }
                if (sourceOwner != target && targetOwner != source) {
                    pair(sourceOwner, targetOwner, pair);
                }
            }
        }
    }

    private static void pair(int one, int other, Pair pair) {
        if (one >= 0 && other >= 0 && one != other) {
            pair.of(one, other);
        }
    }

    private static void mark(int vertex, float weight, float[] sum) {
        SplittableRandom random = new SplittableRandom(vertex);
        for (int i = 0; i < MARKS; i++) {
            int bits = random.nextInt();
            sum[(bits >>> 1) % SIZE] += (bits & 1) == 0 ? weight : -weight;
        }
    }

    private static void add(byte[] vector, float weight, float[] sum) {
        if (!Float.isFinite(weight)) {
            return;
        }
        for (int i = 0; i < SIZE; i++) {
            sum[i] += weight * vector[i];
        }
    }

    /** Chỉ hướng của vector là quan trọng, nên kéo dài hay co lại cho vừa khoảng của {@code byte}. */
    private static byte[] pack(float[] sum) {
        float most = 0;
        for (float value : sum) {
            most = Math.max(most, Math.abs(value));
        }
        byte[] packed = new byte[SIZE];
        if (most > 0) {
            for (int i = 0; i < SIZE; i++) {
                packed[i] = (byte) Math.round(sum[i] * Byte.MAX_VALUE / most);
            }
        }
        return packed;
    }

    private static float length(byte[] vector) {
        int sum = 0;
        for (byte value : vector) {
            sum += value * value;
        }
        return (float) Math.sqrt(sum);
    }
}
