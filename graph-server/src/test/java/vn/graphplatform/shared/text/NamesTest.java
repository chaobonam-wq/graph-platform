package vn.graphplatform.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NamesTest {
    private static final List<String> ALL = List.of("Đồ thị mới", "Môi trường", "Kho moi");

    private static List<String> search(String query) {
        return Names.search(ALL, query, Function.identity());
    }

    @Test
    @DisplayName("Gõ không dấu thì tìm bất kể dấu, gõ có dấu thì tìm đúng dấu, hoa thường như nhau")
    void marks() {
        assertThat(search("moi")).isEqualTo(ALL);
        assertThat(search("DO THI")).containsExactly("Đồ thị mới");
        assertThat(search("mới")).containsExactly("Đồ thị mới");
        assertThat(search("MÔI")).containsExactly("Môi trường");
        assertThat(search("  ")).isEqualTo(ALL);
    }

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "thu_nhập, thu_nhập_tháng",
                "ho ten, họ_tên",
                "Tuỏi, tuổi",
                "tên, họ_tên",
                "xyz, -",
                "a, -",
                "lương, -",
                "'', -"
            })
    @DisplayName("Gõ sai tên thì gợi ý tên gần giống nhất, không có tên nào giống thì thôi")
    void hints(String wrong, String close) {
        assertThat(Names.hint(wrong, List.of("họ_tên", "thu_nhập_tháng", "tuổi", "nghề_nghiệp")))
                .isEqualTo(close == null ? "" : ". Tên gần giống: '" + close + "'");
    }

    @Test
    @DisplayName("Tra ngược từ chữ trong dữ liệu: phải khớp trọn tên, gõ có dấu thì "
            + "đúng dấu, gõ không dấu thì dấu nào cũng được")
    void matchesWholeNames() {
        Function<String, List<String>> matcher = Names.matcher(List.of("thị thu", "thi thu", "Thu"));
        assertThat(matcher.apply(" Thị Thu ")).containsExactly("thị thu", "thi thu");
        assertThat(matcher.apply("Thị Thư")).containsExactly("thi thu");
        assertThat(matcher.apply("THU")).containsExactly("Thu");
        assertThat(matcher.apply("Nguyễn Thị Thu")).isEmpty();
    }

    @Test
    @DisplayName("Chữ có dấu viết kiểu tách rời (như máy Mac) vẫn tìm ra")
    void composed() {
        assertThat(search(Normalizer.normalize("mới", Normalizer.Form.NFD))).containsExactly("Đồ thị mới");
        assertThat(Names.search(
                        List.of(Normalizer.normalize("Đồ thị", Normalizer.Form.NFD)), "đồ thị", Function.identity()))
                .hasSize(1);
    }
}
