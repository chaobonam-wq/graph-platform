package vn.graphplatform.algorithm.olap.embedding;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.function.IntUnaryOperator;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/**
 * Giá trị của một thuộc tính số, hoặc thời điểm, của mọi đỉnh hay mọi cạnh cùng loại. {@link Double#NaN} là không có.
 *
 * @param even giá trị trải đều, như ngày sinh. Còn lại, như số tiền, thì gấp đôi mới đáng kể chứ hơn nhau vài đồng thì
 *     không
 */
record NumberColumn(String property, boolean even, double[] values) {
    static boolean fits(Property property) {
        return property.single() && property.dataType().ordered();
    }

    static NumberColumn of(Property property, int size) {
        double[] values = new double[size];
        Arrays.fill(values, Double.NaN);
        return new NumberColumn(property.name(), property.dataType() == DataType.DATE, values);
    }

    void set(int at, Object value) {
        if (value instanceof Number number) {
            values[at] = number.doubleValue();
        } else if (value instanceof LocalDateTime time) {
            values[at] = time.toEpochSecond(ZoneOffset.UTC);
        }
    }

    /** Trung bình của các giá trị rơi vào cùng một chỗ. @param place chỗ của từng giá trị, số âm là bỏ qua */
    NumberColumn mean(int size, IntUnaryOperator place) {
        double[] sum = new double[size];
        int[] count = new int[size];
        for (int i = 0; i < values.length; i++) {
            if (Double.isNaN(values[i])) {
                continue;
            }
            int at = place.applyAsInt(i);
            if (at < 0) {
                continue;
            }
            sum[at] += values[i];
            count[at]++;
        }
        for (int i = 0; i < size; i++) {
            sum[i] /= count[i];
        }
        return new NumberColumn(property, even, sum);
    }

    /**
     * Đưa về cùng một thước đo với mọi cột khác (z-score): 0 là trung bình, {@link EmbeddingLayout#UNIT} là lệch một độ
     * lệch chuẩn. Không có giá trị thì coi như trung bình.
     *
     * @return null nếu ai cũng như ai, cột không giúp phân biệt được gì
     */
    byte[] standard() {
        double[] scaled = even
                ? values
                : Arrays.stream(values)
                        .map(value -> Math.signum(value) * Math.log1p(Math.abs(value)))
                        .toArray();
        double mean = Arrays.stream(scaled)
                .filter(value -> !Double.isNaN(value))
                .average()
                .orElse(0);
        double spread = Math.sqrt(Arrays.stream(scaled)
                .filter(value -> !Double.isNaN(value))
                .map(value -> (value - mean) * (value - mean))
                .average()
                .orElse(0));
        if (spread <= 1e-9 * Math.abs(mean)) {
            return null;
        }
        byte[] standard = new byte[scaled.length];
        for (int i = 0; i < scaled.length; i++) {
            double units = Math.rint((scaled[i] - mean) / spread * EmbeddingLayout.UNIT);
            standard[i] = (byte) (Double.isNaN(units) ? 0 : Math.clamp(units, -Byte.MAX_VALUE, Byte.MAX_VALUE));
        }
        return standard;
    }
}
