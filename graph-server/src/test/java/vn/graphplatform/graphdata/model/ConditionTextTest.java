package vn.graphplatform.graphdata.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.PropertyKey.WriteType;

@DisplayName("ELE: cách viết điều kiện trong JSON")
class ConditionTextTest {
    private static final PropertyKey AGE = key("tuổi", DataType.INT, Cardinality.SINGLE);
    private static final PropertyKey TAGS = key("nhãn", DataType.TEXT, Cardinality.SET);

    private static PropertyKey key(String name, DataType type, Cardinality cardinality) {
        return new PropertyKey(
                1, name, type, cardinality, AggregateType.NONE, WriteType.OLTP, Map.of(), LocalDateTime.now());
    }

    private static List<Condition> read(PropertyKey key, Object written) {
        return ConditionText.read(key, written, false);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            P.eq(18)            | EQ
            P.neq(18)           | NEQ
            P.lt(18)            | LT
            P.lte(18)           | LTE
            P.gt(18)            | GT
            P.gte(18)           | GTE
            P.contains(18)      | CONTAINS
            P.textcontains(18)  | SEARCH
            """)
    @DisplayName("Mỗi phép so một giá trị")
    void oneValue(String text, Operator operator) {
        assertThat(read(AGE, text)).containsExactly(new Condition("tuổi", operator, 18));
    }

    @Test
    @DisplayName("Các phép so nhiều giá trị, và khoảng thì gồm đầu nhỏ, không gồm đầu lớn")
    void manyValues() {
        assertThat(read(AGE, "P.between(1, 5)"))
                .containsExactly(new Condition("tuổi", Operator.GTE, 1), new Condition("tuổi", Operator.LT, 5));
        assertThat(read(AGE, "P.inside(1, 5)"))
                .containsExactly(new Condition("tuổi", Operator.GT, 1), new Condition("tuổi", Operator.LT, 5));
        assertThat(read(AGE, "P.outside(1, 5)"))
                .containsExactly(new Condition("tuổi", Operator.OUTSIDE, List.of(1, 5)));
        assertThat(read(TAGS, "P.within(\"a, b\", \"c\")"))
                .containsExactly(new Condition("nhãn", Operator.IN, List.of("a, b", "c")));
        assertThat(read(AGE, "P.gt(2026-01-02 03:04:05)"))
                .as("ngày giờ không cần ngoặc kép")
                .containsExactly(new Condition("tuổi", Operator.GT, "2026-01-02 03:04:05"));
    }

    @Test
    @DisplayName("Không phải phép so thì là bằng, hoặc có chứa nếu thuộc tính giữ nhiều giá trị")
    void plainValues() {
        assertThat(read(AGE, 18)).containsExactly(new Condition("tuổi", Operator.EQ, 18));
        assertThat(read(AGE, List.of(18, 19))).containsExactly(new Condition("tuổi", Operator.IN, List.of(18, 19)));
        assertThat(read(TAGS, "vip")).containsExactly(new Condition("nhãn", Operator.CONTAINS, "vip"));
        assertThat(read(TAGS, List.of("vip", "mới")))
                .containsExactly(
                        new Condition("nhãn", Operator.CONTAINS, "vip"),
                        new Condition("nhãn", Operator.CONTAINS, "mới"));
        assertThat(ConditionText.read(TAGS, "P.gt(1)", true))
                .as("đang tìm đúng chữ này")
                .containsExactly(new Condition("nhãn", Operator.CONTAINS, "P.gt(1)"));
    }

    @Test
    @DisplayName("Viết sai thì nói sai ở đâu")
    void wrong() {
        assertThatThrownBy(() -> read(AGE, null)).hasMessageContaining("'tuổi' chưa có giá trị");
        assertThatThrownBy(() -> read(AGE, "P.gt 5")).hasMessageContaining("Không hiểu phép so 'P.gt 5'");
        assertThatThrownBy(() -> read(AGE, "P.near(5)")).hasMessageContaining("Không có phép so 'P.near'");
        assertThatThrownBy(() -> read(AGE, "P.between(5)")).hasMessageContaining("cần 2 giá trị nhưng có 1");
        assertThatThrownBy(() -> read(AGE, "P.gt(5, 6)")).hasMessageContaining("cần 1 giá trị nhưng có 2");
    }
}
