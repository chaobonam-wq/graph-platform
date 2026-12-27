package vn.graphplatform.ingest.load;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.schema.domain.SchemaCounter;
import vn.graphplatform.schema.domain.SchemaDraft;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.script.SchemaScript;

class SplitterTest {
    private static final Schema SCHEMA = schema("""
            schema.propertyKey('mã').asText().create();
            schema.propertyKey('cccd').asText().create();
            schema.propertyKey('số').asInt().create();
            schema.vertexLabel('người').properties('mã', 'cccd').primaryKeys('mã').nullableKeys('cccd').create();
            schema.edgeLabel('chuyển').link('người', 'người').multiTimes().properties('số').sortKeys('số').create();
            """);

    @Test
    @DisplayName(
            "ING-4: các dòng không liên quan thì được chia đều; dòng sửa cùng một thứ thì ở cùng một phần, giữ thứ tự")
    void groupsRowsThatTouchTheSameThing() {
        String vertices = "{\"vertices\": [{\"label\": \"người\", \"fields\": {\"mã\": \"tu\"}}]}";
        assertThat(split(vertices, 8000, 1_000_000, true, false))
                .extracting(List::size)
                .containsOnly(1000);
        assertThat(split(vertices, 8000, 50, true, false)).hasSize(8);
        assertThat(split(vertices, 8000, 1, true, false)).hasSize(1);
        assertThat(split(vertices, 499, 1_000_000, true, false))
                .as("ít dòng quá thì không chia")
                .hasSize(1);

        String edges = "{\"edges\": [{\"label\": \"chuyển\", \"source\": [\"tu\"], \"target\": [\"toi\"], "
                + "\"fields\": {\"số\": \"so\"}}]}";
        assertThat(split(edges, 8000, 100, false, true))
                .as("cùng đầu cạnh nhưng khác cạnh thì vẫn chia được")
                .hasSize(8);
        assertThat(split(edges, 8000, 100, true, true).stream()
                        .mapToInt(List::size)
                        .max()
                        .orElseThrow())
                .as("đỉnh cũng đang được ghi thì các cạnh dính vào nhau")
                .isGreaterThan(7000);
    }

    private static Schema schema(String script) {
        SchemaDraft draft = new SchemaDraft(
                new Graph(1L, "DEFAULT", "thu", "thu", "", 1, true, false, Graph.Changes.OFF, "", LocalDateTime.now()),
                new Schema(0, List.of(), List.of(), List.of()),
                new SchemaCounter(1L, 0, 0, 0, 0));
        SchemaScript.run(script, draft);
        return draft.schema();
    }

    private static List<List<SourceRow>> split(String mapping, int rows, int people, boolean vertices, boolean edges) {
        Random random = new Random(rows + people);
        List<SourceRow> all = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            all.add(SourceRow.of(
                    "" + i,
                    Map.of("tu", "p" + random.nextInt(people), "toi", " p" + random.nextInt(people), "so", i % 10)));
        }
        Mapping rules = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue(mapping, Mapping.class);
        List<List<SourceRow>> parts = new Splitter(rules, SCHEMA, vertices, edges, true).split(all, 8);
        assertThat(parts.stream().mapToInt(List::size).sum()).isEqualTo(rows);
        Map<Object, Integer> owner = new HashMap<>();
        int misplaced = 0;
        for (int p = 0; p < parts.size(); p++) {
            int last = -1;
            for (SourceRow sourceRow : parts.get(p)) {
                Object from = sourceRow.values().get("tu");
                Object thing = vertices
                        ? from
                        : List.of(
                                from,
                                sourceRow.values().get("toi"),
                                sourceRow.values().get("so"));
                Integer other = owner.putIfAbsent(thing, p);
                int place = Integer.parseInt(sourceRow.place());
                if (other != null && other != p || place < last) {
                    misplaced++;
                }
                last = place;
            }
        }
        assertThat(misplaced).isZero();
        return parts;
    }
}
