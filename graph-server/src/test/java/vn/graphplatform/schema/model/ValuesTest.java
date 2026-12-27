package vn.graphplatform.schema.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.shared.error.DomainException;

/** ELE-1: đổi giá trị giữa JSON và Java. */
class ValuesTest {
    private static Object parse(DataType type, Object raw) {
        return Values.parse("x", type, raw);
    }

    private static void refused(DataType type, Object raw, String message) {
        assertThatThrownBy(() -> parse(type, raw))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(message);
    }

    @Test
    @DisplayName("Số: nhận số và chữ gồm số, không cắt phần lẻ, không cho vượt khoảng")
    void numbers() {
        assertThat(parse(DataType.INT, 30)).isEqualTo(30);
        assertThat(parse(DataType.INT, "30")).isEqualTo(30);
        assertThat(parse(DataType.INT, 30.0)).isEqualTo(30);
        assertThat(parse(DataType.LONG, "9223372036854775807")).isEqualTo(Long.MAX_VALUE);
        assertThat(parse(DataType.BYTE, -128)).isEqualTo((byte) -128);
        assertThat(parse(DataType.FLOAT, 0.5)).isEqualTo(0.5f);
        assertThat(parse(DataType.DOUBLE, "-0.0")).isEqualTo(0.0);
        refused(DataType.INT, 30.5, "phải là số nguyên không quá 2,1 tỷ (INT)");
        refused(DataType.INT, "ba mươi", "phải là số nguyên không quá 2,1 tỷ (INT)");
        refused(DataType.INT, 2_147_483_648L, "nằm ngoài khoảng");
        refused(DataType.BYTE, 128, "nằm ngoài khoảng");
        refused(DataType.LONG, "1e999999999", "nằm ngoài khoảng");
        refused(DataType.DOUBLE, "1e999", "nằm ngoài khoảng");
        refused(DataType.FLOAT, 1e300, "nằm ngoài khoảng");
        refused(DataType.DOUBLE, Double.NaN, "nằm ngoài khoảng");
        refused(DataType.INT, true, "phải là số nguyên không quá 2,1 tỷ (INT)");
    }

    @Test
    @DisplayName("Ngày: có hoặc không có giờ, ngày không có thật thì từ chối")
    void dates() {
        assertThat(parse(DataType.DATE, "2026-12-23")).isEqualTo(LocalDateTime.of(2026, 12, 23, 0, 0));
        assertThat(parse(DataType.DATE, "2026-12-23 14:30:05")).isEqualTo(LocalDateTime.of(2026, 12, 23, 14, 30, 5));
        assertThat(parse(DataType.DATE, "2026-12-23T14:30:05.120"))
                .isEqualTo(LocalDateTime.of(2026, 12, 23, 14, 30, 5, 120_000_000));
        assertThat(Values.show(parse(DataType.DATE, "2026-12-23"))).isEqualTo("2026-12-23 00:00:00.000");
        refused(DataType.DATE, "2026-02-30", "phải là ngày, viết như 2026-01-31 (DATE)");
        refused(DataType.DATE, "23/12/2026", "phải là ngày, viết như 2026-01-31 (DATE)");
        refused(DataType.DATE, 5, "phải là ngày, viết như 2026-01-31 (DATE)");
    }

    @Test
    @DisplayName("Các kiểu còn lại")
    void others() {
        UUID id = UUID.randomUUID();
        assertThat(parse(DataType.UUID, id.toString())).isEqualTo(id);
        refused(DataType.UUID, "1-1-1-1-1", "phải là mã UUID");
        assertThat(parse(DataType.BLOB, "SOG6v24="))
                .isEqualTo(new byte[] {'H', (byte) 0xe1, (byte) 0xba, (byte) 0xbf, 'n'});
        assertThat(Values.show(parse(DataType.BLOB, "SOG6v24="))).isEqualTo("SOG6v24=");
        refused(DataType.BLOB, "không phải base64", "phải là dữ liệu viết bằng base64 (BLOB)");
        assertThat(parse(DataType.BOOLEAN, "true")).isEqualTo(true);
        refused(DataType.BOOLEAN, "có", "phải là true hoặc false (BOOLEAN)");
        refused(DataType.TEXT, 5, "phải là chữ (TEXT)");
    }

    @Test
    @DisplayName("Danh sách, tập hợp và giá trị trống")
    void collections() {
        Property set = new Property("x", true, DataType.INT, Cardinality.SET);
        Property list = new Property("x", true, DataType.INT, Cardinality.LIST);
        assertThat(Values.parse(set, List.of(1, "2", 1))).isEqualTo(List.of(1, 2));
        assertThat(Values.parse(list, "3, 1, 3")).isEqualTo(List.of(3, 1, 3));
        assertThat(Values.parse(list, List.of())).isNull();
        assertThat(Values.parse(list, "")).isNull();
        assertThat(Values.parse(new Property("x", true, DataType.INT, Cardinality.SINGLE), ""))
                .isNull();
        assertThat(Values.parse(new Property("x", true, DataType.TEXT, Cardinality.SINGLE), ""))
                .isEqualTo("");
    }
}
