package vn.graphplatform.store.bytes;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BytesTest {
    @Test
    void readsBackEveryType() {
        List<Object> values = List.of(
                true,
                (byte) -3,
                7,
                -9_000_000_000L,
                1.5f,
                -0.25,
                "Nguyễn Văn A",
                "",
                "a\0b\0",
                LocalDateTime.of(1969, 12, 31, 23, 59, 59, 999_000_000),
                UUID.randomUUID(),
                List.of("x", List.of(1, 2)));
        for (Object value : values) {
            ByteReader in = new ByteReader(
                    new ByteWriter().value(value).value(null).number(5).bytes());
            assertThat(in.value()).isEqualTo(value);
            assertThat(in.value()).isNull();
            assertThat(in.number()).isEqualTo(5);
            assertThat(in.more()).isFalse();
        }
        assertThat((byte[]) new ByteReader(bytes(new byte[] {1, 0, -1})).value())
                .containsExactly(1, 0, -1);
    }

    @Test
    void growsAtAnyPosition() {
        for (int length = 0; length < 200; length++) {
            byte[] before = new byte[length];
            for (Object value : List.of(7L, 0.5, "chữ", new UUID(1, 2))) {
                ByteReader in = new ByteReader(
                        new ByteWriter().raw(before).value(value).number(9).bytes(), length);
                assertThat(in.value()).isEqualTo(value);
                assertThat(in.number()).isEqualTo(9);
            }
        }
    }

    @Test
    void byteOrderIsValueOrder() {
        ordered(Integer.MIN_VALUE, -256, -1, 0, 1, 255, Integer.MAX_VALUE);
        ordered(Long.MIN_VALUE, -1L, 0L, 1L << 40, Long.MAX_VALUE);
        ordered(Double.NEGATIVE_INFINITY, -1e300, -1.5, -1e-300, 0.0, 1e-300, 1.5, 1e300, Double.POSITIVE_INFINITY);
        ordered(-2.5f, -0.5f, 0f, 0.5f, 2.5f);
        ordered("", "\0", "\0a", "a", "a\0", "a\0b", "aa", "b", "Đ", "đ");
        ordered(
                LocalDateTime.of(1900, 1, 1, 0, 0),
                LocalDateTime.of(1970, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 23, 0, 0));
        assertThat(bytes(-0.0)).isEqualTo(bytes(0.0));
    }

    @Test
    void shorterTextComesFirstEvenInTheMiddleOfAKey() {
        byte[] a = new ByteWriter().value("a").value(9).bytes();
        byte[] ab = new ByteWriter().value("ab").value(1).bytes();
        assertThat(Arrays.compareUnsigned(a, ab)).isNegative();
    }

    private static void ordered(Object... values) {
        for (int i = 1; i < values.length; i++) {
            assertThat(Arrays.compareUnsigned(bytes(values[i - 1]), bytes(values[i])))
                    .as("%s < %s", values[i - 1], values[i])
                    .isNegative();
        }
    }

    private static byte[] bytes(Object value) {
        return new ByteWriter().value(value).bytes();
    }
}
