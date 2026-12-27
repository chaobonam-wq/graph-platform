package vn.graphplatform.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WordTokenizerTest {
    @Test
    @DisplayName("Tìm chữ không phân biệt hoa thường, dấu và cách gõ dấu")
    void words() {
        assertThat(WordTokenizer.of("Nguyễn Văn Đức, 30 tuổi")).containsExactly("nguyen", "van", "duc", "30", "tuoi");
        assertThat(WordTokenizer.of("Nguye\u0302\u0303n")).containsExactly("nguyen");
        assertThat(WordTokenizer.of("...")).isEmpty();
    }
}
