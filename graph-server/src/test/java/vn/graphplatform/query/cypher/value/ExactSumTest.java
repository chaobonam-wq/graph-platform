package vn.graphplatform.query.cypher.value;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExactSumTest {
    /** Cộng từng cụm riêng rồi ghép lại, như khi mỗi luồng làm một cụm. */
    private static ExactSum sum(List<? extends Number> numbers, Random random) {
        ExactSum all = new ExactSum();
        for (int from = 0; from < numbers.size(); ) {
            int to = Math.min(numbers.size(), from + 1 + random.nextInt(50));
            ExactSum some = new ExactSum();
            numbers.subList(from, to).forEach(some::add);
            all.add(some);
            from = to;
        }
        return all;
    }

    @Test
    @DisplayName("QRY-14: tổng số thực là số gần tổng thật nhất, cộng theo thứ tự nào và chia cụm thế nào cũng vậy")
    void reals() {
        for (int round = 0; round < 500; round++) {
            Random random = new Random(round);
            List<Double> numbers = new ArrayList<>();
            for (int i = random.nextInt(200); i >= 0; i--) {
                double number = random.nextGaussian() * Math.pow(10, random.nextInt(round % 3 == 0 ? 200 : 20) - 5.0);
                numbers.add(number);
                // Những số triệt tiêu nhau là chỗ cách cộng thường sai nhiều nhất.
                if (random.nextInt(3) == 0) {
                    numbers.add(-number);
                }
            }
            double exact = numbers.stream()
                    .map(BigDecimal::new)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .doubleValue();
            for (int order = 0; order < 4; order++) {
                Collections.shuffle(numbers, random);
                assertThat(sum(numbers, random).result()).as("lượt %d", round).isEqualTo(exact);
            }
        }
    }

    @Test
    @DisplayName("QRY-14: tổng số nguyên chỉ báo quá lớn khi chính kết quả cuối cùng quá lớn")
    void wholes() {
        List<Long> numbers =
                new ArrayList<>(List.of(Long.MAX_VALUE, Long.MAX_VALUE, 5L, Long.MIN_VALUE, Long.MIN_VALUE, -7L));
        Random random = new Random(3);
        for (int i = 0; i < 100; i++) {
            Collections.shuffle(numbers, random);
            assertThat(sum(numbers, random).result()).isEqualTo(-4L);
        }
        numbers.add(Long.MIN_VALUE);
        assertThatThrownBy(() -> sum(numbers, random).result()).hasMessage("Kết quả vượt quá khoảng của số nguyên");
        BigInteger exact = numbers.stream().map(BigInteger::valueOf).reduce(BigInteger.ZERO, BigInteger::add);
        assertThat(sum(numbers, random).doubleValue()).isEqualTo(exact.doubleValue());
    }

    @Test
    @DisplayName("QRY-14: có một số thực thì tổng là số thực; vô cực và NaN theo đúng quy tắc của số thực")
    void mixed() {
        Random random = new Random(1);
        assertThat(sum(List.of(1L, 2L, 0.5), random).result()).isEqualTo(3.5);
        assertThat(sum(List.of(Long.MAX_VALUE, 1.0), random).result()).isEqualTo(9.223372036854775807E18);
        assertThat(sum(List.of(), random).result()).isEqualTo(0L);
        assertThat(sum(List.of(1.0, Double.POSITIVE_INFINITY, -5.0), random).result())
                .isEqualTo(Double.POSITIVE_INFINITY);
        assertThat(sum(List.of(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY), random)
                        .result())
                .isEqualTo(Double.NaN);
        assertThat(sum(List.of(Double.NaN, 1L), random).result()).isEqualTo(Double.NaN);
    }
}
