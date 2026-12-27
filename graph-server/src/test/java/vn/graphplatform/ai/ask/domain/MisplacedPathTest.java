package vn.graphplatform.ai.ask.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MisplacedPathTest {

    @ParameterizedTest
    @DisplayName("Điều kiện đặt giữa đường đi được chuyển ra sau cả đường")
    @CsvSource(
            delimiter = '~',
            quoteCharacter = '\0',
            value = {
                "MATCH (a:người) WHERE search(a.tên, 'Lê Cường')-[r:quen]->(b:người) RETURN b ~ MATCH "
                        + "(a:người)-[r:quen]->(b:người) WHERE search(a.tên, 'Lê Cường') RETURN b",
                "MATCH (a) WHERE a.tên = \"An - [x]\"<-[:quen]-(b)-[:làm_ở]->(c) RETURN c ~ MATCH "
                        + "(a)<-[:quen]-(b)-[:làm_ở]->(c) WHERE a.tên = \"An - [x]\" RETURN c",
                "match (a) where a.tuổi > 30 AND a.tên = 'An' -[:quen]- (b) return b ~ match (a)-[:quen]- "
                        + "(b) WHERE a.tuổi > 30 AND a.tên = 'An' return b"
            })
    void moves(String wrong, String right) {
        assertThat(MisplacedPath.fix(wrong)).isEqualTo(right);
    }

    @ParameterizedTest
    @DisplayName("Đường đi tới RETURN mới viết được đưa về MATCH")
    @CsvSource(
            delimiter = '~',
            quoteCharacter = '\0',
            value = {
                "MATCH (a:người) WHERE search(a.tên, 'An') RETURN a, (a)-[r:làm_ở]->(b:công_ty), b LIMIT "
                        + "10 ~ MATCH (a:người) WHERE search(a.tên, 'An') MATCH (a)-[r:làm_ở]->(b:công_ty) "
                        + "RETURN a, r, b LIMIT 10",
                "MATCH (a) RETURN (a)<-[r]-(b) ~ MATCH (a) MATCH (a)<-[r]-(b) RETURN r"
            })
    void bringsThePathBack(String wrong, String right) {
        assertThat(MisplacedPath.fix(wrong)).isEqualTo(right);
    }

    @ParameterizedTest
    @DisplayName("Danh sách theo đường đi mà viết như lấy từ danh sách có sẵn thì bỏ phần thừa")
    @CsvSource(
            delimiter = '~',
            quoteCharacter = '\0',
            value = {
                "MATCH (a:người) RETURN a, [r IN (a)-[r]->() | r] ~ MATCH (a:người) RETURN a, [(a)-[r]->() | r]",
                "MATCH (a) RETURN [ x in (a)<-[:quen]-(x) WHERE x.tuổi > 3 | x.tên] ~ MATCH (a) RETURN [ "
                        + "(a)<-[:quen]-(x) WHERE x.tuổi > 3 | x.tên]"
            })
    void readsAListOfPaths(String wrong, String right) {
        assertThat(MisplacedPath.fix(wrong)).isEqualTo(right);
    }

    @ParameterizedTest
    @DisplayName("Câu không mắc lỗi này thì giữ nguyên")
    @CsvSource(
            delimiter = '~',
            quoteCharacter = '\0',
            value = {
                "MATCH (a:người)-[r:quen]->(b) WHERE search(a.tên, 'An') RETURN b",
                "MATCH (a) RETURN a",
                "MATCH (a) WHERE a.tên = 'x-[y]->(z)' RETURN a",
                "MATCH (a) RETURN a.tên, size([(a)-[r:quen]->(b) | b])",
                "MATCH (a) RETURN [x IN a.thẻ | x], '[r IN (a)-[r]->() | r]'",
                "MATCH (a) RETURN a, (a)-[:quen]->(b)"
            })
    void leavesTheRest(String query) {
        assertThat(MisplacedPath.fix(query)).isEqualTo(query);
    }

    @ParameterizedTest
    @DisplayName("Mô hình lặp mãi một đoạn thì câu dài bao nhiêu cũng đọc xong ngay")
    @ValueSource(
            strings = {
                ",  ",
                "a, ",
                " ",
                "(",
                "(a)-[x",
                "MATCH ",
                "MATCH (a) WHERE b ",
                "WHERE ",
                "-",
                "-- ",
                "--(",
                "--(b) c ",
                "'x' ",
                "'",
                "\\",
                "RETURN a, ",
                "[r IN ",
                "[r IN (a)-"
            })
    void neverHangs(String again) {
        for (String start : new String[] {"RETURN a", "MATCH (a) WHERE b", "MATCH ", "RETURN (a)-[r"}) {
            assertTimeoutPreemptively(
                    Duration.ofSeconds(5),
                    () -> MisplacedPath.fix(start + again.repeat(100_000 / again.length())),
                    start);
        }
    }
}
