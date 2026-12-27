package vn.graphplatform.algorithm.olap.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NumberColumnTest {
    private static byte[] standard(boolean even, double... values) {
        return new NumberColumn("x", even, values).standard();
    }

    @Test
    @DisplayName("Mọi cột về cùng một thước đo: 0 là trung bình, 32 là một độ lệch chuẩn, "
            + "không có giá trị thì coi như trung bình")
    void standard() {
        assertThat(standard(true, 10, 20, Double.NaN)).containsExactly(-32, 32, 0);
        assertThat(standard(true, 1e9, 2e9)).containsExactly(-32, 32);
        assertThat(standard(true, 7, 7, 7)).isNull();
        assertThat(standard(true, Double.NaN, Double.NaN)).isNull();
        assertThat(standard(false)).isNull();
    }

    @Test
    @DisplayName("Số tiền thì so theo gấp mấy lần, nên một người giàu nhất không làm mọi người khác trông như nhau")
    void ratio() {
        byte[] money = standard(false, 1e6, 1e7, 1e8, 1e9);
        assertThat(money[1] - money[0]).isCloseTo(money[2] - money[1], within(1));
        assertThat(money[3] - money[2]).isCloseTo(money[1] - money[0], within(1));
        double[] many = new double[1000];
        many[0] = 1e300;
        assertThat(standard(false, many)[0]).isEqualTo(Byte.MAX_VALUE);
    }

    @Test
    @DisplayName("Trung bình theo chỗ bỏ qua giá trị thiếu và chỗ âm, chỗ không có gì thì để trống")
    void mean() {
        double[] mean = new NumberColumn("x", false, new double[] {1, 3, Double.NaN, 100})
                .mean(3, i -> i == 3 ? -1 : i / 2)
                .values();
        assertThat(mean[0]).isEqualTo(2);
        assertThat(mean[1]).isNaN();
        assertThat(mean[2]).isNaN();
    }
}
