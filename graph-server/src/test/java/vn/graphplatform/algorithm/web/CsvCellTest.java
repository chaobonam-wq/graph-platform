package vn.graphplatform.algorithm.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CsvCellTest {
    @Test
    @DisplayName("File CSV mở bằng Excel: chữ trông như công thức thì được thêm dấu nháy, số âm thì giữ nguyên")
    void formulas() {
        assertThat(AlgorithmController.cell("=HYPERLINK(\"http://a\")")).isEqualTo("\"'=HYPERLINK(\"\"http://a\"\")\"");
        assertThat(AlgorithmController.cell("+84 912")).isEqualTo("\"'+84 912\"");
        assertThat(AlgorithmController.cell("@An")).isEqualTo("\"'@An\"");
        assertThat(AlgorithmController.cell("-1.5E-7")).isEqualTo("\"-1.5E-7\"");
        assertThat(AlgorithmController.cell("An, Bình")).isEqualTo("\"An, Bình\"");
        assertThat(AlgorithmController.cell("")).isEqualTo("\"\"");
    }
}
