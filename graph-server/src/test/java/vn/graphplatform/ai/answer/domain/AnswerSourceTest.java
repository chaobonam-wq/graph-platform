package vn.graphplatform.ai.answer.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AnswerSourceTest {
    private static AnswerSource source(int length) {
        return source(length, length);
    }

    private static AnswerSource source(int length, int brief) {
        return new AnswerSource(AnswerSource.Kind.DOCUMENT, "Nguồn", "x".repeat(length), "x".repeat(brief), Map.of());
    }

    private static List<Integer> fit(int room, int... lengths) {
        // Chỗ bị cắt có thêm một dòng nói là còn nữa, không tính vào độ dài.
        return AnswerSource.fit(
                        IntStream.of(lengths).mapToObj(AnswerSourceTest::source).toList(), room)
                .stream()
                .map(answerSource ->
                        (int) answerSource.text().chars().filter(c -> c == 'x').count())
                .toList();
    }

    @Test
    @DisplayName(
            "AI-7: nguồn ngắn được giữ nguyên, chỗ còn lại chia đều cho nguồn dài, nên câu hỏi luôn vừa sức mô hình")
    void sharesTheRoom() {
        assertThat(fit(100, 30, 40)).containsExactly(30, 40);
        assertThat(fit(100, 500, 20, 500)).containsExactly(40, 20, 40);
        assertThat(fit(100, 60, 45)).containsExactly(55, 45);
        assertThat(fit(100)).isEmpty();
    }

    @Test
    @DisplayName("AI-7: thiếu chỗ thì viết gọn nguồn dài nhất trước, gọn vừa đủ thì dừng, gọn hết mà vẫn dài mới cắt")
    void writesBrieflyBeforeCutting() {
        assertThat(AnswerSource.fit(List.of(source(50, 20), source(40, 10)), 100))
                .extracting(answerSource -> answerSource.text().length())
                .containsExactly(50, 40);
        assertThat(AnswerSource.fit(List.of(source(90, 20), source(70, 10)), 100))
                .extracting(answerSource -> answerSource.text().length())
                .containsExactly(20, 70);
        assertThat(AnswerSource.fit(List.of(source(90, 60), source(80, 40)), 100))
                .extracting(answerSource -> answerSource.text().length())
                .containsExactly(60, 40);
        assertThat(AnswerSource.fit(List.of(source(900, 600), source(80, 40)), 100))
                .extracting(AnswerSource::text)
                .satisfies(texts -> {
                    assertThat(texts.getFirst())
                            .startsWith("x".repeat(60))
                            .doesNotContain("x".repeat(61))
                            .contains("còn nữa");
                    assertThat(texts.getLast()).hasSize(40);
                });
    }

    @Test
    @DisplayName("Cắt ở cuối dòng và nói rõ là còn nữa, để mô hình không tưởng đó là tất cả")
    void cutsWholeLines() {
        assertThat(GraphText.cut("một\nhai\nba", 100)).isEqualTo("một\nhai\nba");
        assertThat(GraphText.cut("một\nhai\nba", 8)).isEqualTo("một\nhai\n(còn nữa nhưng không ghi hết)");
        assertThat(GraphText.cut("một\nhai\nba", 5)).isEqualTo("một\n(còn nữa nhưng không ghi hết)");
        assertThat(GraphText.cut("một dòng rất dài", 8)).isEqualTo("một dòng\n(còn nữa nhưng không ghi hết)");
    }
}
