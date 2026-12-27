package vn.graphplatform.algorithm.similar;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import vn.graphplatform.algorithm.olap.embedding.EmbeddingLayout;

/** Chấm các vector khác giống vector này tới đâu: mỗi mặt một điểm từ 0 tới 1, điểm chung là trung bình các mặt. */
public final class SimilarityScorer {
    /** Hai giá trị khác nhau của một thuộc tính có vài lựa chọn thì coi như lệch bằng hai số lấy ngẫu nhiên. */
    private static final double DIFFERENT = 2;

    private final EmbeddingLayout.Kind kind;
    private final byte[] mine;
    private final double length;

    public SimilarityScorer(EmbeddingLayout.Kind kind, byte[] mine) {
        this.kind = kind;
        this.mine = mine;
        this.length = length(mine);
    }

    /** Có gì để so ở mặt này không. Đỉnh đứng một mình thì không có quan hệ nào để so. */
    public boolean has(SimilarityAspect similarityAspect) {
        return switch (similarityAspect) {
            case RELATIONS -> length > 0;
            case ACTIVITY -> kind.activity() > 0;
            case TRAITS -> kind.numbers() + kind.choices() > 0;
        };
    }

    public double score(byte[] other, Collection<SimilarityAspect> by) {
        double sum = 0;
        for (SimilarityAspect similarityAspect : by) {
            sum += score(other, similarityAspect);
        }
        return sum / by.size();
    }

    /** Điểm ở từng mặt, thiếu những mặt không có gì để so. */
    public Map<SimilarityAspect, Double> scores(byte[] other) {
        Map<SimilarityAspect, Double> scores = new EnumMap<>(SimilarityAspect.class);
        for (SimilarityAspect similarityAspect : SimilarityAspect.values()) {
            if (has(similarityAspect)) {
                scores.put(similarityAspect, round(score(other, similarityAspect)));
            }
        }
        return scores;
    }

    private double score(byte[] other, SimilarityAspect similarityAspect) {
        int traits = EmbeddingLayout.RELATIONS + kind.activity();
        return switch (similarityAspect) {
            case RELATIONS -> relations(other);
            case ACTIVITY -> close(apart(other, EmbeddingLayout.RELATIONS, traits), kind.activity());
            case TRAITS ->
                close(
                        apart(other, traits, traits + kind.numbers()) + different(other, traits + kind.numbers()),
                        kind.numbers() + kind.choices());
        };
    }

    /** Cosin của góc giữa hai vector. */
    private double relations(byte[] other) {
        int product = 0;
        for (int i = 0; i < EmbeddingLayout.RELATIONS; i++) {
            product += mine[i] * other[i];
        }
        return product <= 0 ? 0 : product / (length * length(other));
    }

    /** Bình phương khoảng cách, tính bằng độ lệch chuẩn. */
    private double apart(byte[] other, int from, int to) {
        int sum = 0;
        for (int i = from; i < to; i++) {
            sum += (mine[i] - other[i]) * (mine[i] - other[i]);
        }
        return (double) sum / (EmbeddingLayout.UNIT * EmbeddingLayout.UNIT);
    }

    private double different(byte[] other, int from) {
        int count = 0;
        for (int i = from; i < mine.length; i++) {
            if (mine[i] != other[i]) {
                count++;
            }
        }
        return count * DIFFERENT;
    }

    /** Ba chữ số là quá đủ để đọc. */
    public static double round(double score) {
        return Math.rint(score * 1000) / 1000;
    }

    private static double close(double apart, int columns) {
        return Math.exp(-apart / columns);
    }

    private static double length(byte[] vector) {
        int sum = 0;
        for (int i = 0; i < EmbeddingLayout.RELATIONS; i++) {
            sum += vector[i] * vector[i];
        }
        return Math.sqrt(sum);
    }
}
