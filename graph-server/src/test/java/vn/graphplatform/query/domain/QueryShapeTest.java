package vn.graphplatform.query.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.graphplatform.query.model.Language;

/** Những lần chạy nào được coi là cùng một câu. */
class QueryShapeTest {
    @ParameterizedTest
    @DisplayName("OPS-9: bỏ giá trị, giữ nhãn và tên thuộc tính, nên câu chỉ khác giá trị thì chung một dạng")
    @CsvSource(delimiter = '|', quoteCharacter = '~', textBlock = """
            CYPHER    | MATCH (n:người) WHERE n.tuổi > 30 AND n.tên = 'An' RETURN n LIMIT 10 | MATCH (n:người) WHERE n.tuổi > ? AND n.tên = ? RETURN n LIMIT ?
            CYPHER    | MATCH (n1:v2)   RETURN  n1.x3 | MATCH (n1:v2) RETURN n1.x3
            CYPHER    | MATCH (a)-[*1..3]->(b) WHERE a.x = 1.5 RETURN b | MATCH (a)-[*1..3]->(b) WHERE a.x = ? RETURN b
            CYPHER    | MATCH (n) WHERE id(n) IN ['a', 'b','c'] RETURN n | MATCH (n) WHERE id(n) IN [?…] RETURN n
            CYPHER    | MATCH (n {tên: $ten1}) RETURN n | MATCH (n {tên: $ten1}) RETURN n
            CYPHER    | profile MATCH (n) RETURN count(n) | MATCH (n) RETURN count(n)
            CYPHER    | explain MATCH (n) RETURN count(n) | ~~
            CYPHER    | MATCH (n) WHERE n.tên = 'O\\'Neil (cũ), 5' RETURN n | MATCH (n) WHERE n.tên = ? RETURN n
            GREMLIN   | g.V('an').out('biết', 'quen').has('tên', 'Bình').values('tên') | g.V(?).out('biết', 'quen').has('tên', ?).values('tên')
            GREMLIN   | g.V().hasLabel("người").has('tuổi', gt(18)).limit(5) | g.V().hasLabel("người").has('tuổi', gt(?)).limit(?)
            GREMLIN   | g.V().has('mã', within('a', 'b')).count() | g.V().has('mã', within(?…)).count()
            GREMLIN   | g.addV('người').property(id, 'an').property('tên', 'An') | g.addV('người').property(id, ?).property('tên', ?)
            ALGORITHM | {"algorithm":"page_rank","params":{"alpha":0.85}} | {"algorithm":"page_rank"}
            """)
    void shape(Language language, String content, String expected) {
        assertThat(QueryShape.of(language, content)).isEqualTo(expected);
    }

    @Test
    @DisplayName("OPS-9: câu dài nhất, ngoặc và nháy không đóng cũng rút gọn được ngay")
    void hostile() {
        for (String part : new String[] {"'", "\"\\", "(", "1", "?, ", "a(b,", "  "}) {
            String content = part.repeat(20_000 / part.length());
            assertTimeout(Duration.ofSeconds(1), () -> {
                assertThat(QueryShape.of(Language.GREMLIN, content)).hasSizeLessThanOrEqualTo(1000);
                assertThat(QueryShape.of(Language.CYPHER, content)).hasSizeLessThanOrEqualTo(1000);
            });
        }
    }
}
