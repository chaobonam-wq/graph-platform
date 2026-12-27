package vn.graphplatform.algorithm.olap.community;

import java.util.stream.IntStream;
import vn.graphplatform.algorithm.olap.engine.AdjacencyArray;

/**
 * Bước chia nhỏ của thuật toán Leiden: trong mỗi nhóm mà Louvain vừa tìm được, bắt đầu lại với mỗi đỉnh một phần rồi
 * gộp dần, chỉ gộp những phần gắn đủ chặt với cả nhóm. Nhờ vậy không có phần nào bị đứt thành hai mảng rời.
 */
final class GroupRefiner {
    private final AdjacencyArray links;
    private final double[] strength;
    private final int[] group;
    private final double resolution;
    private final double total;

    /** Phần của từng đỉnh, lấy số của một đỉnh trong đó. */
    private final int[] part;
    /** Tổng sức nối của các đỉnh trong một phần. */
    private final double[] sum;
    /** Tổng trọng số nối một phần với những phần khác cùng nhóm. */
    private final double[] tied;
    /** Đỉnh đã vào chung phần với đỉnh khác thì không đổi nữa. */
    private final boolean[] joined;
    /** Đỉnh đang xét nối với từng phần bao nhiêu. Xét xong đỉnh nào thì trả về 0. */
    private final double[] shared;

    /**
     * @param group nhóm của từng đỉnh
     * @param total tổng trọng số của mọi cạnh, tính cả hai chiều
     */
    GroupRefiner(AdjacencyArray links, double[] strength, int[] group, double resolution, double total) {
        int size = links.size();
        this.links = links;
        this.strength = strength;
        this.group = group;
        this.resolution = resolution;
        this.total = total;
        this.part = IntStream.range(0, size).toArray();
        this.sum = strength.clone();
        this.tied = new double[size];
        this.joined = new boolean[size];
        this.shared = new double[size];
    }

    /** @param groups số nhóm */
    int[] refine(int groups) {
        double[] whole = new double[groups];
        for (int v = 0; v < part.length; v++) {
            whole[group[v]] += strength[v];
            tied[v] = tiesInsideGroup(v);
        }
        for (int v = 0; v < part.length; v++) {
            double all = whole[group[v]];
            if (!joined[v] && isWellTied(tied[v], strength[v], all)) {
                join(v, all);
            }
        }
        return part;
    }

    private double tiesInsideGroup(int v) {
        double ties = 0;
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            if (group[links.to()[i]] == group[v]) {
                ties += links.weight()[i];
            }
        }
        return ties;
    }

    /** Phần này gắn với phần còn lại của nhóm ít nhất bằng mức trông đợi khi nối ngẫu nhiên. */
    private boolean isWellTied(double ties, double weight, double all) {
        return !(ties < resolution * weight * (all - weight) / total);
    }

    /** Cho đỉnh này vào phần có lợi nhất, nếu có phần nào có lợi. */
    private void join(int v, double all) {
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            if (group[links.to()[i]] == group[v]) {
                shared[part[links.to()[i]]] += links.weight()[i];
            }
        }
        int best = bestPart(v, all);
        if (best != v) {
            part[v] = best;
            joined[v] = true;
            joined[best] = true;
            sum[best] += strength[v];
            tied[best] += tied[v] - 2 * shared[best];
        }
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            shared[part[links.to()[i]]] = 0;
        }
    }

    /** Hai phần có lợi như nhau thì chọn số nhỏ hơn, để lần nào chạy cũng ra một kết quả. */
    private int bestPart(int v, double all) {
        double most = 0;
        int best = v;
        for (int i = links.start()[v]; i < links.start()[v + 1]; i++) {
            int other = part[links.to()[i]];
            if (group[links.to()[i]] != group[v] || !isWellTied(tied[other], sum[other], all)) {
                continue;
            }
            double gain = shared[other] - resolution * strength[v] * sum[other] / total;
            if (gain > most || gain == most && best != v && other < best) {
                most = gain;
                best = other;
            }
        }
        return best;
    }
}
