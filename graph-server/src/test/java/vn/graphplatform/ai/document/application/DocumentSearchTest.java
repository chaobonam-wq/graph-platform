package vn.graphplatform.ai.document.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentSearchTest {
    @Test
    @DisplayName("Trộn hai cách tìm: đứng cao ở cả hai cách tìm thì lên đầu, bằng điểm thì theo cách tìm theo nghĩa")
    void mixesTheTwoLists() {
        assertThat(DocumentSearch.fuse(List.of(1L, 2L), List.of(2L, 1L), 5)).containsExactly(2L, 1L);
        assertThat(DocumentSearch.fuse(List.of(1L, 2L, 3L), List.of(2L, 4L), 3)).containsExactly(2L, 1L, 4L);
        assertThat(DocumentSearch.fuse(List.of(7L, 5L), List.of(), 1)).containsExactly(7L);
    }
}
