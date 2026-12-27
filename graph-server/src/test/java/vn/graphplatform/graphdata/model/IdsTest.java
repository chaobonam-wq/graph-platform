package vn.graphplatform.graphdata.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IdsTest {
    @Test
    @DisplayName("Nối các phần của ID rồi tách lại không lẫn nhau")
    void joinedIds() {
        for (List<String> parts :
                List.of(List.of("a!b", "c"), List.of("a", "b!c"), List.of("`", "!"), List.of("", ""), List.of("x"))) {
            assertThat(Ids.split(Ids.join(parts, '!'), '!')).isEqualTo(parts);
        }
        assertThat(Ids.join(List.of("a!b", "c"), '!')).isNotEqualTo(Ids.join(List.of("a", "b!c"), '!'));
        long first = Ids.next();
        assertThat(Ids.next()).isGreaterThan(first).isLessThan(1L << 53);
    }
}
