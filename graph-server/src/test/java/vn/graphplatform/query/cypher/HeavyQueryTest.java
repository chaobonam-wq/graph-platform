package vn.graphplatform.query.cypher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/** Những câu viết ra để làm nặng máy chủ, dù vô tình hay cố ý. */
@AppTest
class HeavyQueryTest {
    @Autowired
    Lab lab;

    private Graph graph;

    @BeforeEach
    void open() {
        graph = lab.modern();
    }

    @Test
    @DisplayName("QRY-1: ngoặc lồng nhau nhiều lớp vẫn đọc xong ngay, vì mỗi chỗ chỉ thử đọc thành mẫu một lần")
    void nestedBrackets() {
        int deep = 60;
        String maps = "RETURN " + "({a:".repeat(deep) + "1" + "})".repeat(deep) + " AS x";
        String minus = "RETURN " + "({a:".repeat(deep) + "1" + "}).a - 1".repeat(deep) + " AS x";
        assertTimeout(Duration.ofSeconds(20), () -> {
            assertThat(lab.run(graph, Language.CYPHER, maps).rows()).hasSize(1);
            assertThat(lab.run(graph, Language.CYPHER, minus).first()).containsExactly(1L - deep);
        });
    }

    @ParameterizedTest
    @DisplayName("QRY-1: danh sách và chữ dài cũng được tính vào phần bộ nhớ của câu, dù nằm trong một dòng")
    @ValueSource(
            strings = {
                "RETURN size([x IN range(1, 40) | range(1, 1000000)])",
                "RETURN size([x IN range(1, 40) | [y IN range(1, 1000000) | y]])",
                "UNWIND range(1, 1000) AS x RETURN reduce(s = 'ab', y IN range(1, 18) | s + s)",
                "UNWIND range(1, 40) AS x WITH x, range(1, 1000000) AS l ORDER BY x RETURN size(l)",
                "UNWIND range(1, 40) AS x WITH DISTINCT range(x, 1000000) AS l RETURN count(*)",
                "UNWIND range(1, 40) AS x WITH collect(range(x, 1000000)) AS l RETURN size(l)",
                "RETURN size(reduce(l = [], x IN range(1, 40) | l + [range(1, 1000000)]))",
                "RETURN reduce(l = [1], x IN range(1, 60) | [l, l])",
                "UNWIND range(1, 2000) AS x WITH x, reduce(s = 'ab', y IN range(1, 18) | s + s) + x AS s "
                        + "ORDER BY x RETURN size(s)"
            })
    void bigValues(String text) {
        assertThatThrownBy(() -> lab.run(graph, Language.CYPHER, text))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("bộ nhớ");
    }

    @ParameterizedTest
    @DisplayName("QRY-1: tạo ra rồi bỏ đi ngay thì không tính, nên câu dài mà gọn vẫn chạy hết")
    @ValueSource(
            strings = {
                "UNWIND range(1, 3000) AS x RETURN sum(size(range(1, 5000)))",
                "UNWIND range(1, 3000) AS x WITH x WHERE size([y IN range(1, 2000) | y]) = 2000 RETURN count(*)",
                "RETURN size([x IN range(1, 3000) WHERE size(range(1, 5000)) > 1 | x])",
                "RETURN size([x IN range(1, 3000) | size(range(1, 5000))])",
                "RETURN all(x IN range(1, 3000) WHERE size(range(1, 5000)) = 5000)",
                "RETURN size(reduce(l = [], x IN range(1, 5000) | l + x))",
                "WITH range(1, 20000) AS all UNWIND all AS x WITH all, x ORDER BY x DESC RETURN count(x)"
            })
    void passingValues(String text) {
        assertThat(lab.run(graph, Language.CYPHER, text).rows()).hasSize(1);
    }
}
