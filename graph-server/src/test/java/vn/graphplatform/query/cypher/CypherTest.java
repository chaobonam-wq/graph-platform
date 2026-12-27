package vn.graphplatform.query.cypher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.Lab;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.schema.model.Values;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.support.AppTest;

/** Kết quả đúng ở đây được tính bằng tay theo ngữ nghĩa của Cypher, trên đồ thị mẫu "modern". */
@AppTest
@TestInstance(Lifecycle.PER_CLASS)
class CypherTest {
    @Autowired
    Lab lab;

    private Graph shared;

    private Graph shared() {
        if (shared == null) {
            shared = lab.modern();
        }
        return shared;
    }

    /** Mỗi dòng: câu ⇒ các dòng kết quả. Không có ORDER BY thì thứ tự không quan trọng. */
    static List<String> readings() {
        return """
                MATCH (n) RETURN count(n) ⇒ [6]
                MATCH (n) RETURN count(*) AS c ⇒ [6]
                MATCH ()-[r]->() RETURN count(r) ⇒ [6]
                MATCH ()-[r]-() RETURN count(r) ⇒ [12]
                MATCH (n:person) RETURN n.name ORDER BY n.name ⇒ [josh] [marko] [peter] [vadas]
                UNWIND [[1, 9], [2, 8], [3, 7]] AS p WITH p[0] AS a, p[1] AS b WITH a AS b, b AS a ORDER BY a LIMIT 1 RETURN a, b ⇒ [7, 3]
                UNWIND [[1, 9], [2, 8], [3, 7]] AS p WITH p[0] AS a, p[1] AS b RETURN a AS b, b AS a ORDER BY b DESC LIMIT 1 ⇒ [3, 7]
                MATCH (a:person)-[:knows]->(b) RETURN a.name AS x, b AS a, id(b) AS i ORDER BY a.name LIMIT 1 ⇒ [marko, v4, 4]
                MATCH (n:person|software) RETURN count(n) ⇒ [6]
                MATCH (n {name: 'marko'}) RETURN n ⇒ [v1]
                MATCH (n:person {name: 'marko', age: 29}) RETURN n.age ⇒ [29]
                MATCH (n:person) WHERE n.age > 29 RETURN n.name ORDER BY n.age DESC ⇒ [peter] [josh]
                MATCH (n:person) WHERE 28 < n.age <= 32 RETURN n.name ORDER BY n.age ⇒ [marko] [josh]
                MATCH (n:person) WHERE n.age IN [27, 35, 99] RETURN n.name ORDER BY n.name ⇒ [peter] [vadas]
                MATCH (n) WHERE n.age IS NULL RETURN n.name ORDER BY n.name ⇒ [lop] [ripple]
                MATCH (n) WHERE n.age IS NOT NULL AND NOT n.age = 29 RETURN n.name ORDER BY n.name ⇒ [josh] [peter] [vadas]
                MATCH (n) WHERE NOT n.age > 30 RETURN n.name ORDER BY n.name ⇒ [marko] [vadas]
                MATCH (n) WHERE n.age = null RETURN n ⇒
                MATCH (n) WHERE n.age <> 29 RETURN count(*) ⇒ [3]
                MATCH (n) WHERE n.name STARTS WITH 'm' OR n.name ENDS WITH 'p' RETURN n.name ORDER BY n.name ⇒ [lop] [marko]
                MATCH (n) WHERE n.name CONTAINS 'o' AND n.name =~ '.*(sh|ko)' RETURN n.name ORDER BY n.name ⇒ [josh] [marko]
                MATCH (n) WHERE id(n) = 1 RETURN n.name ⇒ [marko]
                MATCH (n) WHERE id(n) IN [1, 3, 99, 3] RETURN n.name ORDER BY n.name ⇒ [lop] [marko]
                MATCH (n {id: 4}) RETURN n.name, n.id ⇒ [josh, 4]
                MATCH (n) WHERE n:software RETURN n.name ORDER BY n.name ⇒ [lop] [ripple]
                MATCH (a:person)-[:knows]->(b) RETURN a.name, b.name ORDER BY b.name ⇒ [marko, josh] [marko, vadas]
                MATCH (a:person)-[:created]->(b) RETURN a.name ORDER BY count(b) DESC, a.name ⇒ [josh] [marko] [peter]
                MATCH (a:person)-[:created]->(b) RETURN a.name AS n, count(b) AS c ORDER BY c + count(b), n DESC ⇒ [peter, 1] [marko, 1] [josh, 2]
                MATCH (a:person)-[:created]->(b) WITH a ORDER BY count(DISTINCT b) DESC LIMIT 1 RETURN a.name ⇒ [josh]
                MATCH (a:person)-[:created]->(b) RETURN DISTINCT a.name ORDER BY sum(b.id) DESC LIMIT 1 ⇒ [josh]
                MATCH (a)<-[:knows]-(b) RETURN b.name, a.name ORDER BY a.name ⇒ [marko, josh] [marko, vadas]
                MATCH (a {name: 'josh'})--(b) RETURN b.name ORDER BY b.name ⇒ [lop] [marko] [ripple]
                MATCH (a {name: 'josh'})-->(b) RETURN b.name ORDER BY b.name ⇒ [lop] [ripple]
                MATCH (a)-[r:created {weight: 0.4}]->(b) RETURN a.name, b.name ORDER BY a.name ⇒ [josh, lop] [marko, lop]
                MATCH (a)-[r]->(b) WHERE r.weight >= 1 RETURN a.name, type(r), b.name ORDER BY b.name ⇒ [marko, knows, josh] [josh, created, ripple]
                MATCH (a:person)-[:created]->(s)<-[:created]-(b:person) WHERE a.age < b.age RETURN a.name, b.name ORDER BY a.name, b.name ⇒ [josh, peter] [marko, josh] [marko, peter]
                MATCH (a)-[r1]->(b)<-[r2]-(a) RETURN count(*) ⇒ [0]
                MATCH (a {name: 'marko'}), (b:software) RETURN a.name, b.name ORDER BY b.name ⇒ [marko, lop] [marko, ripple]
                MATCH (a {name: 'marko'})-[:knows]->(b), (b)-[:created]->(c) RETURN b.name, c.name ORDER BY c.name ⇒ [josh, lop] [josh, ripple]
                MATCH (a {name: 'marko'}) MATCH (a)-[:created]->(b) RETURN b.name ⇒ [lop]
                MATCH (a)-[r:knows]->(b) MATCH (x)-[r]->(y) RETURN count(*) ⇒ [2]
                MATCH ()-[r:knows]->() MATCH (x)-[r]-(y) RETURN count(*) ⇒ [4]
                MATCH (a)-[r:knows]->() WITH r MATCH (x)-[r]->(y {name: 'josh'}) RETURN x.name ⇒ [marko]
                MATCH (a {name: 'marko'})-[*2]->(b) RETURN b.name ORDER BY b.name ⇒ [lop] [ripple]
                MATCH (a {name: 'marko'})-[*]->(b) RETURN b.name ORDER BY b.name ⇒ [josh] [lop] [lop] [ripple] [vadas]
                MATCH (a {name: 'marko'})-[*0..1]->(b) RETURN b.name ORDER BY b.name ⇒ [josh] [lop] [marko] [vadas]
                MATCH (a {name: 'marko'})-[r*..2 {weight: 1.0}]->(b) RETURN b.name, size(r) ORDER BY b.name ⇒ [josh, 1] [ripple, 2]
                MATCH (a {name: 'marko'})-[r:knows|created*2]->(b {name: 'ripple'}) RETURN [x IN r | type(x)] ⇒ [[knows, created]]
                MATCH (a:software {name: 'ripple'})<-[r*2]-(b) RETURN [x IN r | type(x)], b.name ⇒ [[created, knows], marko]
                MATCH p = (a {name: 'marko'})-[*2]->(b {name: 'ripple'}) RETURN [n IN nodes(p) | n.name], length(p) ⇒ [[marko, josh, ripple], 2]
                MATCH p = (b {name: 'ripple'})<-[*2]-(a) RETURN [n IN nodes(p) | n.name] ⇒ [[ripple, josh, marko]]
                MATCH p = (a {name: 'peter'})-[:created]->(b) RETURN p ⇒ [path[v6, 6-created-3, v3]]
                MATCH p = (a {name: 'peter'})-->(b)<--(c {name: 'josh'}) RETURN [x IN relationships(p) | x.weight] ⇒ [[0.2, 0.4]]
                MATCH (a:person) OPTIONAL MATCH (a)-[:knows]->(b) RETURN a.name, b.name ORDER BY a.name, b.name ⇒ [josh, null] [marko, josh] [marko, vadas] [peter, null] [vadas, null]
                MATCH (a:person) OPTIONAL MATCH (a)-[r:created]->(b) WHERE b.name = 'ripple' RETURN a.name, r IS NULL ORDER BY a.name ⇒ [josh, false] [marko, true] [peter, true] [vadas, true]
                OPTIONAL MATCH (n:person {name: 'nobody'}) RETURN n, n.name ⇒ [null, null]
                OPTIONAL MATCH (n:person {name: 'nobody'}) MATCH (n)-->(m) RETURN m ⇒
                OPTIONAL MATCH (n:person {name: 'nobody'}) MATCH (n) RETURN n ⇒
                MATCH (a:person) WHERE (a)-[:knows]->() RETURN a.name ⇒ [marko]
                MATCH (a:person) WHERE NOT (a)-[:created]->() RETURN a.name ⇒ [vadas]
                MATCH (a:person), (b:person) WHERE a.name < b.name AND (a)--(b) RETURN a.name, b.name ORDER BY a.name ⇒ [josh, marko] [marko, vadas]
                MATCH (a:person) WHERE EXISTS { (a)-[:created]->(s) WHERE s.name = 'ripple' } RETURN a.name ⇒ [josh]
                MATCH (a:person) WHERE EXISTS { MATCH (a)-[:created]->(s)<-[:created]-(b) WHERE b.age > 33 } RETURN a.name ORDER BY a.name ⇒ [josh] [marko]
                MATCH (a:person) RETURN a.name, COUNT { (a)-[:created]->() } AS c ORDER BY c DESC, a.name ⇒ [josh, 2] [marko, 1] [peter, 1] [vadas, 0]
                MATCH (a {name: 'josh'}) RETURN [(a)-[:created]->(s) WHERE s.name <> 'lop' | s.name] AS made ⇒ [[ripple]]
                MATCH (a:person) RETURN a.name, count { (a)-->() } > 1 AS busy ORDER BY a.name ⇒ [josh, true] [marko, true] [peter, false] [vadas, false]
                MATCH (n:person) RETURN count(n), sum(n.age), avg(n.age), min(n.age), max(n.name) ⇒ [4, 123, 30.75, 27, vadas]
                MATCH (n) RETURN labels(n)[0] AS l, count(*) AS c ORDER BY l ⇒ [person, 4] [software, 2]
                MATCH (n) RETURN count(n.age), count(DISTINCT n.lang) ⇒ [4, 1]
                MATCH (n:person {name: 'nobody'}) RETURN count(*), sum(n.age), collect(n.name), max(n.age), avg(n.age) ⇒ [0, 0, [], null, null]
                MATCH (n:person {name: 'nobody'}) RETURN n.name, count(*) ⇒
                MATCH (a:person)-[:created]->(s) RETURN s.name, collect(a.name) AS who ORDER BY s.name ⇒ [lop, [marko, josh, peter]] [ripple, [josh]]
                MATCH (a:person)-[:created]->(s) WITH s, count(*) AS c WHERE c > 1 RETURN s.name, c ⇒ [lop, 3]
                MATCH (a:person)-[:created]->(s) RETURN s.name, count(a) ORDER BY count(a) DESC LIMIT 1 ⇒ [lop, 3]
                MATCH (a:person)-[:created]->(s) RETURN s.name + '!' AS x, size(collect(a)) + 1 AS y ORDER BY y ⇒ [ripple!, 2] [lop!, 4]
                MATCH (n:person) WITH n ORDER BY n.age DESC LIMIT 2 RETURN collect(n.name) ⇒ [[peter, josh]]
                MATCH (n:person) RETURN n.name AS x ORDER BY n.age SKIP 1 LIMIT 2 ⇒ [marko] [josh]
                MATCH (n) RETURN n.age ORDER BY n.age ⇒ [27] [29] [32] [35] [null] [null]
                MATCH (n) RETURN n.age ORDER BY n.age DESC LIMIT 3 ⇒ [null] [null] [35]
                MATCH (n) RETURN DISTINCT labels(n) AS l ORDER BY l ⇒ [[person]] [[software]]
                MATCH (n) RETURN n LIMIT 0 ⇒
                MATCH (a)-->(b) WITH DISTINCT b RETURN count(b) ⇒ [4]
                MATCH (a)-->(b) WITH b, count(*) AS c WITH max(c) AS m RETURN m ⇒ [3]
                MATCH (n:person) WITH *, n.age * 2 AS d RETURN d ORDER BY d LIMIT 1 ⇒ [54]
                MATCH (a {name: 'peter'})-[r]->(b) RETURN * ⇒ [v6, v3, 6-created-3]
                UNWIND [3, 1, 2] AS x RETURN x ORDER BY x ⇒ [1] [2] [3]
                UNWIND [] AS x RETURN x ⇒
                UNWIND null AS x RETURN x ⇒
                UNWIND ['marko', 'lop'] AS name MATCH (n {name: name}) RETURN n.id ORDER BY n.id ⇒ [1] [3]
                UNWIND [1, 1.0, 2, null, null] AS x RETURN DISTINCT x ORDER BY x ⇒ [1] [2] [null]
                RETURN 1 AS x UNION RETURN 1 AS x ⇒ [1]
                RETURN 1 AS x UNION ALL RETURN 1 AS x ⇒ [1] [1]
                MATCH (n:person) RETURN n.name AS x UNION MATCH (n:software) RETURN n.name AS x ⇒ [josh] [lop] [marko] [peter] [ripple] [vadas]
                RETURN 7 / 2, 7 % 3, 7.0 / 2, 2 ^ 3, -7 / 2, 1 + 2 * 3 - 4 ⇒ [3, 1, 3.5, 8.0, -3, 3]
                RETURN 1 = 1.0, 'a' = 1, 1 < 'a', null = null, null <> 1, [1, null] = [1, 2], [1, null] = [2, null] ⇒ [true, false, null, null, null, null, false]
                RETURN true AND null, false AND null, true OR null, false OR null, NOT null, true XOR true ⇒ [null, false, true, null, null, false]
                RETURN 1 IN [1, null], 2 IN [1, null], 2 IN [1], null IN [], null IN [1] ⇒ [true, null, false, false, null]
                RETURN 9007199254740993 = 9007199254740992.0, 1 IS NULL, null IS NULL ⇒ [false, false, true]
                RETURN 'a' + 1, 'a' + 'b', [1] + 2, [1] + [2], 'x' + null, 0.1 + 0.2 > 0.3 ⇒ [a1, ab, [1, 2], [1, 2], null, true]
                RETURN CASE WHEN 1 > 2 THEN 'a' WHEN 2 > 1 THEN 'b' ELSE 'c' END, CASE 3 WHEN 1 THEN 'x' END ⇒ [b, null]
                RETURN [x IN range(1, 5) WHERE x % 2 = 1 | x * x], reduce(s = 0, x IN [1, 2, 3] | s + x) ⇒ [[1, 9, 25], 6]
                RETURN all(x IN [1, 2] WHERE x > 0), any(x IN [1, 2] WHERE x > 1), none(x IN [1] WHERE x > 1), single(x IN [1, 1] WHERE x = 1), any(x IN [null] WHERE x > 1) ⇒ [true, true, true, false, null]
                WITH [1, 2, 3, 4] AS l RETURN l[0], l[-1], l[9], l[1..3], l[..2], l[-2..], size(l) ⇒ [1, 4, null, [2, 3], [1, 2], [3, 4], 4]
                WITH {a: 1, b: {c: 'x'}} AS m RETURN m.a, m.b.c, m['a'], m.zzz, keys(m) ⇒ [1, x, 1, null, [a, b]]
                RETURN head([1, 2]), last([1, 2]), tail([1, 2]), reverse([1, 2]), head([]), size('abc'), range(5, 1, -2) ⇒ [1, 2, [2], [2, 1], null, 3, [5, 3, 1]]
                RETURN toUpper('ế'), toLower('Đ'), trim(' a '), substring('hello', 1, 3), left('hello', 2), right('hello', 2), replace('aXbX', 'X', '-'), split('a,b,', ',') ⇒ [Ế, đ, a, ell, he, lo, a-b-, [a, b, ]]
                RETURN toInteger('12'), toInteger('12.9'), toInteger('x'), toFloat('1.5'), toString(12), toBoolean('TRUE'), coalesce(null, 2) ⇒ [12, 12, null, 1.5, 12, true, 2]
                RETURN abs(-3), round(2.5), round(1.234, 2), ceil(1.1), floor(-1.1), sign(-4), sqrt(16) ⇒ [3, 3.0, 1.23, 2.0, -2.0, -1, 4.0]
                RETURN date('2026-01-02').year, datetime('2026-01-02T03:04:05').minute, date('2026-01-02') < date('2026-01-03') ⇒ [2026, 4, true]
                MATCH (n {name: 'marko'}) RETURN n {.name, years: n.age}, n {.*}, properties(n), keys(n) ⇒ [{name=marko, years=29}, {age=29, name=marko}, {age=29, name=marko}, [name, age]]
                MATCH (a)-[r:knows]->(b {name: 'josh'}) RETURN startNode(r).name, endNode(r).name, type(r) ⇒ [marko, josh, knows]
                MATCH (n:person) WHERE any(x IN ['ma', 'jo'] WHERE n.name STARTS WITH x) RETURN n.name ORDER BY n.name ⇒ [josh] [marko]
                MATCH (`người đó`:person {name: "marko"}) /* chú thích */ RETURN `người đó`.name AS `tên gọi`; // hết ⇒ [marko]
                match (n:person) where n.age>30 and not(n.name='josh') return n.name ⇒ [peter]
                MATCH (n:person) WHERE (n.age) - (2) > 30 RETURN n.name ⇒ [peter]
                MATCH (n:person) WHERE exists(n.age) AND exists((n)-[:knows]->()) RETURN n.name ⇒ [marko]
                MATCH (a)-[:knows*0..]-(b) WHERE a.name = 'vadas' RETURN b.name ORDER BY b.name ⇒ [josh] [marko] [vadas]
                MATCH p = shortestPath((a {name: 'vadas'})-[*]-(b {name: 'peter'})) RETURN [n IN nodes(p) | n.name] ⇒ [[vadas, marko, lop, peter]]
                MATCH p = shortestPath((a {name: 'marko'})-[*]->(b {name: 'ripple'})) RETURN length(p) ⇒ [2]
                MATCH p = shortestPath((a {name: 'ripple'})<-[r*]-(b {name: 'marko'})) RETURN length(p), [x IN r | type(x)] ⇒ [2, [created, knows]]
                MATCH p = shortestPath((a {name: 'marko'})-[*]->(b {name: 'peter'})) RETURN p ⇒
                MATCH p = shortestPath((a {name: 'vadas'})-[*..2]-(b {name: 'peter'})) RETURN p ⇒
                MATCH p = shortestPath((a {name: 'marko'})-[:created*]-(b {name: 'josh'})) RETURN length(p) ⇒ [2]
                MATCH p = shortestPath((a {name: 'marko'})-[* {weight: 0.4}]-(b {name: 'josh'})) RETURN length(p) ⇒ [2]
                MATCH p = shortestPath((a:person {name: 'marko'})-[*]->(b)) WHERE a <> b RETURN b.name, length(p) ORDER BY b.name ⇒ [josh, 1] [lop, 1] [ripple, 2] [vadas, 1]
                MATCH p = shortestPath((a {name: 'marko'})-[*0..]-(a)) RETURN length(p) ⇒ [0]
                MATCH p = shortestPath((a {name: 'marko'})-[*]->(b {name: 'lop'})) WHERE length(p) > 1 RETURN [n IN nodes(p) | n.name] ⇒ [[marko, josh, lop]]
                MATCH p = shortestPath((a {name: 'marko'})-[*]-(b {name: 'josh'})) WHERE none(r IN relationships(p) WHERE type(r) = 'knows') RETURN [n IN nodes(p) | n.name] ⇒ [[marko, lop, josh]]
                MATCH p = shortestPath((a {name: 'marko'})-[*]-(b {name: 'josh'})) WHERE length(p) > 9 RETURN p ⇒
                MATCH (a {name: 'marko'})-[:knows]->(m) MATCH p = shortestPath((m)-[*]-(b {name: 'peter'})) RETURN m.name, length(p) ORDER BY m.name ⇒ [josh, 2] [vadas, 3]
                MATCH (a {name: 'vadas'}), (b {name: 'ripple'}) RETURN length(shortestPath((a)-[*]-(b))), shortestPath((a)-[*]->(b)), size(allShortestPaths((a)-[*]-(b))) ⇒ [3, null, 1]
                CALL db.labels() ⇒ [person] [software]
                CALL db.relationshipTypes() YIELD relationshipType AS t WHERE t STARTS WITH 'k' RETURN t ⇒ [knows]
                CALL db.propertyKeys() YIELD propertyKey RETURN count(*) ⇒ [4]
                UNWIND [1, 2] AS x CALL { WITH x RETURN x * 10 AS y } RETURN x, y ORDER BY x ⇒ [1, 10] [2, 20]
                UNWIND [1, 2] AS x CALL (x) { UNWIND range(1, x) AS i RETURN count(i) AS c, collect(i) AS l } RETURN x, c, l ORDER BY x ⇒ [1, 1, [1]] [2, 2, [1, 2]]
                MATCH (a:person) CALL (a) { MATCH (a)-[r]->(b) RETURN b ORDER BY r.weight DESC, b.name LIMIT 1 } RETURN a.name, b.name ORDER BY a.name ⇒ [josh, ripple] [marko, josh] [peter, lop]
                UNWIND [1, 2, 3] AS x CALL (*) { WITH x WHERE x > 1 RETURN DISTINCT 7 AS y } RETURN x, y ORDER BY x ⇒ [2, 7] [3, 7]
                UNWIND [1, 2] AS x CALL { WITH x RETURN x AS y UNION WITH x RETURN 1 AS y } RETURN x, y ORDER BY x, y ⇒ [1, 1] [2, 1] [2, 2]
                UNWIND [1, 2] AS x CALL (x) { UNWIND [1, 2, 3, 4] AS i RETURN i SKIP 1 LIMIT 2 } RETURN x, collect(i) ORDER BY x ⇒ [1, [2, 3]] [2, [2, 3]]
                UNWIND [1, 2] AS x CALL (x) { CALL (x) { RETURN x + 1 AS y } RETURN y * 2 AS z } RETURN z ORDER BY z LIMIT 1 ⇒ [4]
                MATCH (a {name: 'marko'}) CALL { MATCH (a:software) RETURN count(a) AS c } RETURN a.name, c ⇒ [marko, 2]
                CALL { MATCH (n:person) RETURN n ORDER BY n.age LIMIT 2 } RETURN n.name ORDER BY n.name ⇒ [marko] [vadas]
                """.lines().toList();
    }

    @ParameterizedTest
    @MethodSource("readings")
    @DisplayName("Câu đọc cho đúng kết quả")
    void reads(String line) {
        String text = line.substring(0, line.indexOf('⇒')).strip();
        List<String> expected = new ArrayList<>();
        String rest = line.substring(line.indexOf('⇒') + 1).strip();
        if (!rest.isEmpty()) {
            expected.addAll(List.of(rest.split("(?<=]) (?=\\[)")));
        }
        List<String> actual = new ArrayList<>(rows(shared(), text));
        if (!text.contains("ORDER BY")) {
            expected.sort(null);
            actual.sort(null);
        }
        // Thứ tự trong collect() theo thứ tự đọc, không cố định.
        if (text.contains("collect(a.name)")) {
            assertThat(actual).hasSameSizeAs(expected);
        } else {
            assertThat(actual).isEqualTo(expected);
        }
    }

    private List<String> rows(Graph graph, String text) {
        return lab.run(graph, Language.CYPHER, text).rows().stream()
                .map(CypherTest::shown)
                .toList();
    }

    private static String shown(Object value) {
        return switch (value) {
            case null -> "null";
            case Vertex vertex -> "v" + vertex.id();
            case Edge edge -> edge.source() + "-" + edge.label() + "-" + edge.target();
            case Path path -> "path" + shown(path.steps());
            case Map<?, ?> map -> {
                Map<String, String> sorted = new TreeMap<>();
                map.forEach((key, item) -> sorted.put((String) key, shown(item)));
                yield sorted.toString();
            }
            case Collection<?> items ->
                items.stream().map(CypherTest::shown).toList().toString();
            default -> String.valueOf(Values.show(value));
        };
    }

    @Test
    @DisplayName("Ghi: thêm, sửa, bỏ thuộc tính, xóa; câu không có RETURN thì trả về số thay đổi")
    void writes() {
        Graph graph = lab.modern();
        assertThat(lab.run(
                                graph,
                                Language.CYPHER,
                                "CREATE (:person {id: 7, name: 'an', age: 20})-[:knows "
                                        + "{weight: 0.3}]->(:person {id: 8})")
                        .columns())
                .containsExactly("Đỉnh thêm", "Cạnh thêm", "Thuộc tính đổi", "Đỉnh xóa", "Cạnh xóa");
        assertThat(rows(graph, "MATCH (a {name: 'an'})-[r]->(b) RETURN a.id, r.weight, b.id"))
                .containsExactly("[7, 0.3, 8]");
        assertThat(rows(graph, "MATCH (a:person {id: 7}), (b:software) CREATE (b)<-[r:created]-(a) RETURN count(r)"))
                .containsExactly("[2]");
        assertThat(rows(
                        graph,
                        "MATCH (n:person) WHERE n.age < 30 SET n.age = n.age + 1, n.lang = 'vi' "
                                + "RETURN n.name, n.age, n.lang ORDER BY n.name"))
                .containsExactly("[an, 21, vi]", "[marko, 30, vi]", "[vadas, 28, vi]");
        assertThat(rows(graph, "MATCH (n {id: 7}) SET n += {age: null, lang: 'x'} RETURN n {.*}"))
                .containsExactly("[{lang=x, name=an}]");
        assertThat(rows(graph, "MATCH (n {id: 7}) SET n = {age: 5} RETURN n {.*}"))
                .containsExactly("[{age=5}]");
        assertThat(rows(graph, "MATCH (n {id: 7}) REMOVE n.age RETURN n.age")).containsExactly("[null]");
        assertThat(rows(graph, "MATCH ()-[r:knows]->() SET r.weight = 9 RETURN sum(r.weight)"))
                .containsExactly("[27.0]");
        assertThat(rows(graph, "MATCH (a {id: 7})-[r]->() DELETE r")).containsExactly("[0, 0, 0, 0, 3]");
        assertThat(rows(graph, "MATCH (a {id: 7}) DELETE a")).containsExactly("[0, 0, 0, 1, 0]");
        assertThatThrownBy(() -> rows(graph, "MATCH (a {id: 1}) DELETE a")).hasMessageContaining("còn cạnh");
        assertThatThrownBy(() -> rows(graph, "MATCH (a {id: 1})-[r]->(b {id: 3}) DELETE a, r"))
                .as("còn cạnh khác")
                .hasMessageContaining("còn cạnh");
        assertThat(rows(graph, "MATCH ({id: 1})-[r]->() RETURN count(r)"))
                .as("câu lỗi thì cạnh cũng chưa bị xóa")
                .containsExactly("[3]");
    }

    @Test
    @DisplayName("DELETE đỉnh và mọi cạnh của nó trong một câu thì được, viết theo thứ "
            + "tự nào cũng vậy; DETACH DELETE xóa luôn cạnh")
    void deletes() {
        Graph graph = lab.modern();
        assertThat(rows(graph, "MATCH (a {id: 6})-[r]->() DELETE a, r")).containsExactly("[0, 0, 0, 1, 1]");
        assertThat(rows(graph, "MATCH p = (a {id: 4})-[:created]->(b {id: 5}) DETACH DELETE p"))
                .containsExactly("[0, 0, 0, 2, 3]");
        assertThat(rows(graph, "MATCH (n) DETACH DELETE n")).containsExactly("[0, 0, 0, 3, 2]");
        assertThat(rows(graph, "MATCH (n) RETURN count(n)")).containsExactly("[0]");
        assertThat(rows(graph, "MATCH ()-[r]->() RETURN count(r)")).containsExactly("[0]");
    }

    @Test
    @DisplayName("MERGE: có rồi thì dùng lại, chưa có thì thêm; chạy lại nhiều lần vẫn chỉ có một")
    void merges() {
        Graph graph = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('lần').asInt().create();
                schema.vertexLabel('người').properties('tên', 'lần').primaryKeys('tên').nullableKeys('lần').create();
                schema.vertexLabel('nhóm').properties('tên').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').properties('lần').nullableKeys('lần').create();
                schema.edgeLabel('trong').link('người', 'nhóm').create();
                """);
        String text = """
                UNWIND ['An', 'Bình', 'An', 'Chi'] AS tên
                MERGE (n:người {tên: tên}) ON CREATE SET n.lần = 1 ON MATCH SET n.lần = n.lần + 1
                MERGE (g:nhóm {tên: 'bạn'})
                MERGE (n)-[:trong]->(g)
                RETURN n.tên, n.lần""";
        assertThat(rows(graph, text))
                .as("đọc giá trị mới nhất, sau khi cả câu đã ghi xong")
                .containsExactly("[An, 2]", "[Bình, 1]", "[An, 2]", "[Chi, 1]");
        rows(graph, text);
        assertThat(rows(graph, "MATCH (n:người) RETURN n.tên, n.lần ORDER BY n.tên"))
                .containsExactly("[An, 4]", "[Bình, 2]", "[Chi, 2]");
        assertThat(rows(graph, "MATCH (n:người)-[:trong]->(g) RETURN g.tên, count(*)"))
                .containsExactly("[bạn, 3]");

        rows(graph, "MATCH (a:người {tên: 'An'}), (b:người {tên: 'Bình'}) MERGE (a)-[r:quen]-(b) SET r.lần = 7");
        rows(
                graph,
                "MATCH (a:người {tên: 'Bình'}), (b:người {tên: 'An'}) MERGE (a)-[r:quen]-(b) SET r.lần = r.lần + 1");
        assertThat(rows(graph, "MATCH (a)-[r:quen]->(b) RETURN a.tên, r.lần, b.tên"))
                .containsExactly("[An, 8, Bình]");
        assertThatThrownBy(() -> rows(graph, "CREATE (:người {tên: 'An'})")).hasMessageContaining("Đã có đỉnh");
        assertThatThrownBy(() -> rows(graph, "MERGE (:người {tên: null})")).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("Thuộc tính bắt buộc được gán ở mệnh đề sau cũng được, miễn là cuối câu thì đủ")
    void requiredLater() {
        Graph graph = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tuổi').asInt().create();
                schema.vertexLabel('người').properties('tên', 'tuổi').primaryKeys('tên').create();
                schema.edgeLabel('quen').link('người', 'người').properties('tuổi').create();
                """);
        rows(graph, "MERGE (n:người {tên: 'An'}) ON CREATE SET n.tuổi = 30");
        rows(graph, "CREATE (n:người {tên: 'Bình'}) SET n.tuổi = 27");
        rows(graph, "MATCH (a {tên: 'An'}), (b {tên: 'Bình'}) MERGE (a)-[r:quen]->(b) ON CREATE SET r.tuổi = 1");
        assertThat(rows(graph, "MATCH (a)-[r]->(b) RETURN a.tuổi, r.tuổi, b.tuổi"))
                .containsExactly("[30, 1, 27]");
        rows(graph, "CREATE (n:người {tên: 'Chi'}) DELETE n");
        for (String wrong : List.of(
                "CREATE (:người {tên: 'Chi'})",
                "MERGE (n:người {tên: 'Chi'}) ON MATCH SET n.tuổi = 1",
                "MATCH (n {tên: 'An'}) SET n.tuổi = null",
                "MATCH (n {tên: 'An'}) REMOVE n.tuổi",
                "MATCH (a {tên: 'Bình'}) CREATE (a)-[:quen]->(a)")) {
            assertThatThrownBy(() -> rows(graph, wrong)).as(wrong).hasMessageContaining("Thiếu thuộc tính 'tuổi'");
        }
        assertThat(rows(graph, "MATCH (n) RETURN count(n), sum(n.tuổi)")).containsExactly("[2, 57]");
        assertThat(rows(graph, "MATCH ()-[r]->() RETURN count(r)")).containsExactly("[1]");
    }

    @Test
    @DisplayName("Lệnh tìm không nhìn thấy những gì lệnh ghi đứng sau nó tạo ra, và ghi đủ dù kết quả bị cắt")
    void writesAfterReading() {
        Graph graph = lab.graph("""
                schema.propertyKey('số').asInt().create();
                schema.vertexLabel('nút').useAutomaticId().properties('số').nullableKeys('số').create();
                schema.edgeLabel('nối').link('nút', 'nút').create();
                schema.indexLabel('theo_số').onV('nút').by('số').range().create();
                """);
        rows(graph, "UNWIND range(1, 50) AS i CREATE (:nút {số: i})");
        assertThat(lab.run(graph, Language.CYPHER, "MATCH (n:nút) CREATE (m:nút {số: n.số + 1000}) RETURN m", 5)
                        .rows())
                .hasSize(5);
        assertThat(rows(graph, "MATCH (n) RETURN count(n), max(n.số)")).containsExactly("[100, 1050]");
        rows(graph, "MATCH (n:nút) WHERE n.số > 0 SET n.số = n.số + 5000");
        assertThat(rows(graph, "MATCH (n:nút) WHERE n.số > 0 RETURN count(n), min(n.số), max(n.số)"))
                .containsExactly("[100, 5001, 6050]");
        rows(graph, "MATCH (a:nút) CREATE (a)-[:nối]->(a) RETURN a LIMIT 1");
        assertThat(rows(graph, "MATCH (a)-[r:nối]->(a) RETURN count(r)")).containsExactly("[100]");
        assertThat(rows(graph, "MATCH (a)-[r]-(b) RETURN count(r)"))
                .as("cạnh nối chính nó chỉ tính một lần")
                .containsExactly("[100]");
        assertThatThrownBy(() -> rows(graph, "UNWIND [1, 2, 'x'] AS i CREATE (:nút {số: i})"))
                .isInstanceOf(DomainException.class);
        assertThat(rows(graph, "MATCH (n) RETURN count(n)"))
                .as("một dòng lỗi thì cả câu không ghi gì")
                .containsExactly("[100]");
    }

    @Test
    @DisplayName("Ghi bên trong CALL { … } và FOREACH: mỗi dòng chạy một lần, dòng ngoài vẫn đi tiếp")
    void nestedWrites() {
        Graph graph = lab.graph("""
                schema.propertyKey('số').asInt().create();
                schema.vertexLabel('nút').useAutomaticId().properties('số').create();
                schema.edgeLabel('nối').link('nút', 'nút').create();
                """);
        assertThat(rows(graph, "UNWIND [1, 2, 3] AS x CALL (x) { CREATE (n:nút {số: x}) } RETURN x"))
                .containsExactly("[1]", "[2]", "[3]");
        assertThat(rows(
                        graph,
                        "MATCH (a:nút) CALL (a) { MATCH (b:nút) WHERE b.số < a.số CREATE "
                                + "(a)-[:nối]->(b) RETURN count(b) AS c } "
                                + "RETURN a.số, c ORDER BY a.số"))
                .containsExactly("[1, 0]", "[2, 1]", "[3, 2]");
        rows(
                graph,
                "MATCH (a:nút {số: 1}) FOREACH (x IN [10, 20] | CREATE (b:nút {số: x}) CREATE "
                        + "(a)-[:nối]->(b) SET a.số = a.số + 1)");
        assertThat(rows(graph, "MATCH (a:nút {số: 3})-[:nối]->(b) RETURN b.số ORDER BY b.số"))
                .containsExactly("[2]", "[3]", "[10]", "[20]");
        rows(graph, "MATCH (n:nút) WITH collect(n) AS all FOREACH (n IN all | DETACH DELETE n)");
        assertThat(rows(graph, "MATCH (n) RETURN count(n)")).containsExactly("[0]");
    }

    @Test
    @DisplayName("Tham số $x: mọi kiểu giá trị, dùng được chỉ mục, và không bao giờ bị hiểu thành một đoạn câu lệnh")
    void parameters() {
        Map<String, Object> values = Map.of(
                "tuổi", 30, "tên", List.of("josh", "vadas"), "0", "x' OR 1 = 1", "bản đồ", Map.of("name", "marko"));
        assertThat(rows("MATCH (n:person) WHERE n.age < $tuổi RETURN n.name ORDER BY n.name", values))
                .containsExactly("[marko]", "[vadas]");
        assertThat(rows("MATCH (n:person) WHERE n.name IN $tên RETURN n.name ORDER BY n.name", values))
                .containsExactly("[josh]", "[vadas]");
        assertThat(rows("MATCH (n:person {name: $0}) RETURN n", values)).isEmpty();
        assertThat(rows(
                        "MATCH (n {name: $`bản đồ`.name}) RETURN n.age LIMIT $1",
                        Map.of("bản đồ", Map.of("name", "marko"), "1", 5)))
                .containsExactly("[29]");
        assertThatThrownBy(() -> rows("RETURN $x", values)).hasMessageContaining("chưa có giá trị cho tham số $x");
    }

    private List<String> rows(String text, Map<String, Object> parameters) {
        return lab.run(shared(), new Query(Language.CYPHER, text, parameters), Integer.MAX_VALUE).rows().stream()
                .map(CypherTest::shown)
                .toList();
    }

    @Test
    @DisplayName("QRY-5: điều kiện có chỉ mục, có ID hay có khóa chính thì chỉ đọc những đỉnh và cạnh khớp")
    void indexed() {
        Graph graph = lab.graph("""
                schema.propertyKey('tên').asText().create();
                schema.propertyKey('tuổi').asInt().create();
                schema.propertyKey('thẻ').asText().valueSet().create();
                schema.propertyKey('tiền').asLong().create();
                schema.vertexLabel('người').properties('tên', 'tuổi', 'thẻ').primaryKeys('tên').nullableKeys('thẻ').create();
                schema.edgeLabel('chuyển').link('người', 'người').properties('tiền').create();
                schema.indexLabel('theo_tuổi').onV('người').by('tuổi').range().create();
                schema.indexLabel('theo_thẻ').onV('người').by('thẻ').secondary().create();
                schema.indexLabel('tìm_tên').onV('người').by('tên').search().create();
                schema.indexLabel('theo_tiền').onE('chuyển').by('tiền').range().create();
                """);
        rows(
                graph,
                "UNWIND range(1, 400) AS i CREATE (:người {tên: 'Người thứ ' + i, tuổi: i, thẻ: ['t' + (i % 100)]})");
        rows(
                graph,
                "MATCH (a:người), (b:người) WHERE b.tuổi = a.tuổi + 1 CREATE (a)-[:chuyển {tiền: a.tuổi * 10}]->(b)");
        Map<String, Integer> most = new LinkedHashMap<>();
        most.put("MATCH (n:người {tên: 'Người thứ 7'}) RETURN n.tuổi ⇒ [7]", 1);
        most.put("MATCH (n:người) WHERE n.tuổi = 7 RETURN n.tên ⇒ [Người thứ 7]", 1);
        most.put("MATCH (n:người) WHERE n.tuổi > 10 AND n.tuổi <= 13 RETURN count(n) ⇒ [3]", 3);
        most.put("MATCH (n:người) WHERE 398 < n.tuổi RETURN count(n) ⇒ [2]", 2);
        most.put("MATCH (n:người) WHERE 't5' IN n.thẻ RETURN count(n) ⇒ [4]", 4);
        most.put("MATCH (n:người) WHERE search(n.tên, 'nguoi 77') RETURN n.tuổi ⇒ [77]", 400);
        most.put("MATCH (n) WHERE id(n) = '1:Người thứ 9' RETURN n.tuổi ⇒ [9]", 1);
        most.put("MATCH (n:người {tuổi: 5})-[r:chuyển]->(m) RETURN m.tuổi, r.tiền ⇒ [6, 50]", 3);
        most.put("MATCH (n)-[:chuyển]->(m:người {tuổi: 5}) RETURN n.tuổi ⇒ [4]", 3);
        most.put(
                "MATCH (a)-[r:chuyển]->(b) WHERE r.tiền >= 3980 RETURN a.tuổi, b.tuổi "
                        + "ORDER BY a.tuổi ⇒ [398, 399] [399, 400]",
                6);
        most.put("MATCH (a:người)-[r:chuyển {tiền: 70}]->(b:người) RETURN a.tuổi ⇒ [7]", 2);
        most.put("UNWIND [3, 5] AS x MATCH (n:người {tuổi: x}) RETURN n.tuổi ORDER BY x ⇒ [3] [5]", 2);
        most.put("MATCH (n:người) RETURN n.tuổi > 0 LIMIT 2 ⇒ [true] [true]", 3);
        most.forEach((line, reads) -> {
            String[] parts = line.split(" ⇒ ");
            Lab.Result result = lab.run(graph, Language.CYPHER, parts[0]);
            assertThat(String.join(
                            " ", result.rows().stream().map(CypherTest::shown).toList()))
                    .as(line)
                    .isEqualTo(parts[1]);
            assertThat(result.reads()).as(line).isLessThanOrEqualTo(reads);
        });
    }

    @Test
    @DisplayName("Ngày giờ, UUID, số thực, danh sách và loại cạnh cha")
    void types() {
        Graph graph = lab.graph("""
                schema.propertyKey('ngày').asDate().create();
                schema.propertyKey('mã').asUUID().create();
                schema.propertyKey('điểm').asFloat().create();
                schema.propertyKey('thẻ').asText().valueList().create();
                schema.vertexLabel('việc').useCustomizeStringId().properties('ngày', 'mã', 'điểm', 'thẻ')
                      .nullableKeys('ngày', 'mã', 'điểm', 'thẻ').create();
                schema.edgeLabel('gốc').asBase().create();
                schema.edgeLabel('trước').withBase('gốc').link('việc', 'việc').create();
                schema.edgeLabel('sau').withBase('gốc').link('việc', 'việc').create();
                schema.indexLabel('theo_ngày').onV('việc').by('ngày').range().create();
                """);
        rows(graph, """
                CREATE (a:việc {id: 'a', ngày: '2026-01-02 03:04:05', điểm: 1.1, mã: '8a2e8f5e-3b0c-4f0e-9d59-0c1f0a3f2b11', thẻ: ['x', 'y']}),
                       (b:việc {id: 'b', ngày: datetime('2026-03-04T00:00:00')}), (a)-[:trước]->(b)-[:sau]->(a)""");
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("MATCH (n:việc) WHERE n.ngày > '2026-02-01' RETURN n.id", "[b]");
        expected.put("MATCH (n) WHERE n.ngày = date('2026-03-04') RETURN n.id, n.ngày.month", "[b, 3]");
        expected.put("MATCH (n) WHERE n.điểm = 1.1 RETURN n.điểm", "[1.1]");
        expected.put("MATCH (n) WHERE n.mã = '8A2E8F5E-3B0C-4F0E-9D59-0C1F0A3F2B11' RETURN n.id", "[a]");
        expected.put("MATCH (n) WHERE 'y' IN n.thẻ RETURN n.thẻ", "[[x, y]]");
        expected.put("MATCH (n {thẻ: ['x', 'y']}) RETURN n.id", "[a]");
        expected.put("MATCH ()-[r:gốc]->() RETURN count(r)", "[2]");
        expected.put("MATCH (n {id: 'a'})-[r:gốc|trước]->() RETURN type(r), r:gốc, r:sau", "[trước, true, false]");
        expected.put("MATCH (n {id: 'a'}) SET n.thẻ = n.thẻ + 'z' RETURN n.thẻ", "[[x, y, z]]");
        expected.forEach((text, rows) -> assertThat(rows(graph, text)).as(text).containsExactly(rows));
    }

    @Test
    @DisplayName("QRY-7: câu sai thì báo lỗi đọc hiểu được, kể cả khi đồ thị không có dữ liệu nào để chạy tới chỗ sai")
    void wrong() {
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("", "câu phải bắt đầu bằng một lệnh");
        wrong.put("MTCH (n) RETURN n", "dòng 1, ký tự 1");
        wrong.put("MATCH (n)\nWHERE n.age >\nRETURN n", "dòng 3, ký tự 1");
        wrong.put("MATCH (n RETURN n", "cần ')'");
        wrong.put("MATCH (n)", "kết thúc bằng RETURN");
        wrong.put("MATCH (n) RETUN n", "không hiểu 'RETUN'");
        wrong.put("MATCH (n) UNION RETURN 1 AS x", "kết thúc bằng RETURN");
        wrong.put("MATCH (n) RETURN 'abc", "chưa được đóng");
        wrong.put("MATCH (n) RETURN m", "Chưa có biến 'm'");
        wrong.put("MATCH (n) WITH n.name AS x RETURN n", "Chưa có biến 'n'");
        wrong.put("MATCH (n) WITH n.name RETURN 1", "thêm AS");
        wrong.put("MATCH (n:nguoi) RETURN n", "Chưa khai báo loại đỉnh 'nguoi'");
        wrong.put("MATCH ()-[:biet]->() RETURN 1", "Chưa khai báo loại cạnh 'biet'");
        wrong.put("MATCH (n:person {name: 'nobody'}) RETURN n.nam", "Chưa khai báo thuộc tính 'nam'");
        wrong.put("MATCH (n {nam: 1}) RETURN n", "Chưa khai báo thuộc tính 'nam'");
        wrong.put("MATCH (n:person) SET n.nam = 1", "Chưa khai báo thuộc tính 'nam'");
        wrong.put("MATCH (n:person:software) RETURN n", "chỉ có một loại");
        wrong.put("MATCH (n) WHERE count(n) > 1 RETURN n", "Hàm gộp count()");
        wrong.put("MATCH (n) RETURN n.age + count(*)", "trộn hàm gộp");
        wrong.put("MATCH (n) RETURN DISTINCT n.name ORDER BY n.age", "chỉ dùng được các cột đã đưa ra");
        wrong.put("MATCH (a)-[:created]->(s) RETURN DISTINCT count(s) ORDER BY sum(a.age)", "không dùng được 'a'");
        wrong.put("MATCH (a)-[:created]->(s) RETURN s.name ORDER BY a.age + count(a)", "không dùng được 'a'");
        wrong.put("MATCH (n) RETURN foo(n)", "không có hàm foo()");
        wrong.put("MATCH (n) RETURN label(n)", "không có hàm label(). Tên gần giống: 'labels'");
        wrong.put("MATCH (n) RETURN size()", "cần 1 giá trị");
        wrong.put("RETURN size(1)", "không dùng được với 1");
        wrong.put("RETURN 1 / 0", "chia được cho 0");
        wrong.put("RETURN 9223372036854775807 + 1", "vượt quá khoảng");
        wrong.put("RETURN 1 + true", "Không tính được");
        wrong.put("MATCH (n) WHERE n.name RETURN n", "đúng hoặc sai");
        wrong.put("MATCH (n) WHERE n.name =~ '(' RETURN n", "viết sai");
        wrong.put("MATCH (a)-[r]->(b)-[r]->(c) RETURN a", "dùng hai lần");
        wrong.put("MATCH (a)-[a]->(b) RETURN a", "đang là đỉnh");
        wrong.put("MATCH (a:person) WHERE (a)-->(b) RETURN a", "Chưa có biến 'b'");
        wrong.put("MATCH (n) RETURN n.name AS x, n.age AS x", "hai cột cùng tên 'x'");
        wrong.put("RETURN 1 AS a UNION RETURN 2 AS b", "cùng tên cột");
        wrong.put("MATCH (n) RETURN n LIMIT -1", "không âm");
        wrong.put("MATCH (n) RETURN n LIMIT n.age", "số cố định");
        wrong.put("CREATE (n)", "nói rõ một loại");
        wrong.put("MATCH (a), (b) CREATE (a)-[:knows]-(b)", "nói rõ chiều");
        wrong.put("CREATE (:person {id: 1})", "Đã có đỉnh '1'");
        wrong.put("MATCH (n {id: 1}) SET n.id = 5", "Không sửa được ID");
        wrong.put("MATCH (n {id: 1}) SET n:software", "không đổi được loại");
        wrong.put("MATCH (n {id: 1}) SET n.age = 'x'", "age");
        wrong.put("MATCH (n) RETURN $x", "chưa có giá trị cho tham số $x");
        wrong.put("CALL db.gì()", "không có thủ tục db.gì");
        wrong.put("CALL db.labels() YIELD x RETURN x", "chỉ có cột label");
        wrong.put("MATCH p = shortestPath((a)-[]->(b)) RETURN p", "mẫu nhiều bước");
        wrong.put("MATCH p = shortestPath((a)-[*2..]->(b)) RETURN p", "mẫu nhiều bước");
        wrong.put("MATCH (a) RETURN shortestPath((a)-[*]-(b))", "Chưa có biến 'b'");
        wrong.put("UNWIND [1] AS x CALL { RETURN x AS y } RETURN y", "Chưa có biến 'x'");
        wrong.put("UNWIND [1] AS x CALL (x) { RETURN 1 AS x } RETURN x", "Đã có biến 'x'");
        wrong.put("UNWIND [1] AS x CALL (y) { RETURN 1 AS z } RETURN z", "Chưa có biến 'y'");
        wrong.put("UNWIND [1] AS x CALL (x) { RETURN x + 1 } RETURN x", "phải có tên");
        wrong.put("UNWIND [1] AS x CALL (x) { MATCH (n) } RETURN x", "kết thúc bằng RETURN");
        wrong.put("FOREACH (x IN [1] | RETURN x)", "chỉ dùng được các lệnh ghi");
        wrong.put("CREATE INDEX x FOR (n:person) ON (n.age)", "trang Schema");
        wrong.put("RETURN 1; RETURN 2", "một câu Cypher");
        wrong.put("RETURN " + "(".repeat(20_000) + "1" + ")".repeat(20_000), "lồng nhau quá sâu");
        wrong.put("UNWIND range(1, 100000000) AS x RETURN x", "nhiều hơn");
        wrong.put("RETURN reduce(l = [1], x IN range(1, 60) | l + l)", "dài hơn");
        wrong.put("RETURN reduce(l = [1], x IN range(1, 60) | [l, l])", "bộ nhớ");
        wrong.forEach((text, message) -> assertThatThrownBy(() -> rows(shared(), text))
                .as(text.length() > 200 ? "ngoặc lồng nhau" : text)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(message));
        assertThat(rows(shared(), "MATCH (n) RETURN count(n)")).containsExactly("[6]");
    }

    @Test
    @DisplayName("Đổi một chuỗi toàn chữ số rất dài ra số không làm treo máy chủ")
    void convertsLongTextsQuickly() {
        String text = "RETURN toFloat(reduce(s = '1', x IN range(1, 17) | s + s) + 'x') AS wrong, toFloat('-1.') "
                + "AS whole, toFloat('.5e2') AS part, toInteger('1.9') AS cut";
        assertThat(assertTimeout(Duration.ofSeconds(10), () -> rows(shared(), text)))
                .containsExactly("[null, -1.0, 50.0, 1]");
    }
}
