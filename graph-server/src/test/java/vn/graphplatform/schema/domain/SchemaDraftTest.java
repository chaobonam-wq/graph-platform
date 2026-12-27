package vn.graphplatform.schema.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.IndexForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.UseForm;
import vn.graphplatform.schema.event.IndexAdded;
import vn.graphplatform.schema.event.LabelRemoved;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.script.SchemaScript;
import vn.graphplatform.schema.script.SchemaScriptWriter;
import vn.graphplatform.shared.error.DomainException;
import vn.graphplatform.shared.error.ErrorCode;

/** Các luật SCH không cần SQL. */
class SchemaDraftTest {
    private static final Graph GRAPH =
            new Graph(1L, "DEFAULT", "thu", "thu", "", 1, true, false, Graph.Changes.OFF, "", LocalDateTime.now());
    private static final String BASE = """
            schema.propertyKey('tên').asText().create();
            schema.propertyKey('tuổi').asInt().create();
            schema.propertyKey('ngày').asDate().create();
            schema.propertyKey('ảnh').asBlob().create();
            schema.propertyKey('thẻ').asText().valueSet().create();
            schema.vertexLabel('người').properties('tên', 'tuổi', 'ngày', 'ảnh', 'thẻ').primaryKeys('tên')
                  .nullableKeys('tuổi', 'ngày', 'ảnh', 'thẻ').create();
            schema.edgeLabel('quen').link('người', 'người').properties('ngày').nullableKeys('ngày').create();
            """;

    private SchemaDraft draft =
            draft(new Schema(0, List.of(), List.of(), List.of()), new SchemaCounter(1L, 0, 0, 0, 0));

    private static SchemaDraft draft(Schema old, SchemaCounter counter) {
        return new SchemaDraft(GRAPH, old, counter);
    }

    private void run(String script) {
        SchemaScript.run(script, draft);
    }

    /** Lưu bản nháp rồi mở bản nháp mới, như hai lần gọi API khác nhau. */
    private void save() {
        draft = draft(draft.schema(), draft.counter());
    }

    private static void refused(ErrorCode code, String message, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(DomainException.class, error -> {
            assertThat(error.getMessage()).contains(message);
            assertThat(error.code()).isEqualTo(code);
        });
    }

    private static void bad(String message, ThrowingCallable call) {
        refused(ErrorCode.INVALID_ARGUMENT, message, call);
    }

    private static PropertyForm property(String name, Map<String, Object> userData) {
        return new PropertyForm(name, null, null, null, null, userData);
    }

    private static ChangeForm change(List<UseForm> properties, List<IndexForm> indexes, List<String> removedIndexes) {
        return new ChangeForm(null, properties, indexes, removedIndexes, null, null, null, null, null);
    }

    @Test
    @DisplayName("SCH-1: tên tiếng Việt được, ký tự lạ thì không")
    void names() {
        run("schema.propertyKey('Quê quán gốc').create()");
        assertThat(draft.schema().property("Quê quán gốc").dataType()).isEqualTo(PropertyKey.DataType.TEXT);
        run("schema.propertyKey('ngày @&$=*?#').create()");
        for (String name : List.of("~id", " tên", "a/b", "a\\b", "a%b", "a;b", "a,b", "a\tb", "x".repeat(129))) {
            bad("Tên thuộc tính", () -> draft.addPropertyKey(property(name, null)));
        }
        bad("Chưa đặt tên", () -> draft.addPropertyKey(property("  ", null)));
        refused(ErrorCode.CONFLICT, "Đã có thuộc tính", () -> draft.addPropertyKey(property("Quê quán gốc", null)));
    }

    @Test
    @DisplayName("SCH-2: thuộc tính đã tạo thì không đổi được kiểu và số lượng giá trị")
    void typeIsFixed() {
        run(BASE);
        save();
        refused(
                ErrorCode.CONFLICT,
                "Đã có thuộc tính 'tuổi'",
                () -> run("schema.propertyKey('tuổi').asText().create()"));
        assertThatThrownBy(() -> run("schema.propertyKey('tuổi').asText().append()"))
                .isInstanceOf(DomainException.class);
        run("schema.propertyKey('tuổi').asInt().ifNotExist().create(); "
                + "schema.propertyKey('tuổi').userdata('đơn vị', 'năm').append()");
        assertThat(draft.schema().property("tuổi")).satisfies(age -> {
            assertThat(age.dataType()).isEqualTo(DataType.INT);
            assertThat(age.cardinality()).isEqualTo(Cardinality.SINGLE);
            assertThat(age.userData()).containsEntry("đơn vị", "năm");
        });
    }

    @Test
    @DisplayName("SCH-3: không xóa được thuộc tính đang dùng, kể cả khi loại dùng nó đang được dọn")
    void propertyInUse() {
        run(BASE + "schema.propertyKey('thừa').create()");
        draft.removePropertyKey("thừa");
        assertThat(draft.hasPropertyKey("thừa")).isFalse();
        bad("đang được loại 'người' dùng", () -> draft.removePropertyKey("tuổi"));
        draft.removeEdgeLabel("quen");
        draft.removeVertexLabel("người");
        bad("đang được dọn", () -> draft.removePropertyKey("tuổi"));
        draft.dropLabel(draft.schema().vertexLabel(1));
        draft.removePropertyKey("tuổi");
    }

    @Test
    @DisplayName("SCH-4: khóa chính phải có, bắt buộc, một giá trị, không phải BLOB")
    void primaryKeys() {
        run(BASE);
        bad(
                "ít nhất một khóa chính",
                () -> run("schema.vertexLabel('a').usePrimaryKeyId().properties('tên').create()"));
        bad(
                "bắt buộc",
                () -> run("schema.vertexLabel('a').properties('tên').nullableKeys('tên').primaryKeys('tên').create()"));
        bad("BLOB", () -> run("schema.vertexLabel('a').properties('ảnh').primaryKeys('ảnh').create()"));
        bad("một giá trị", () -> run("schema.vertexLabel('a').properties('thẻ').primaryKeys('thẻ').create()"));
        bad("không nằm trong", () -> run("schema.vertexLabel('a').properties('tên').primaryKeys('tuổi').create()"));
        bad(
                "không có khóa chính",
                () -> run("schema.vertexLabel('a').useAutomaticId().properties('tên').primaryKeys('tên').create()"));
    }

    @Test
    @DisplayName("SCH-5: thuộc tính thêm sau phải cho phép trống")
    void appendedProperties() {
        run(BASE + "schema.propertyKey('mới').create()");
        bad(
                "phải cho phép trống",
                () -> draft.changeVertexLabel("người", change(List.of(new UseForm("mới", false)), null, null)));
        draft.changeVertexLabel("người", change(List.of(new UseForm("mới", true)), null, null));
        assertThat(draft.schema().vertexLabel("người").property("mới")).isPresent();
        bad(
                "đã có thuộc tính",
                () -> draft.changeVertexLabel("người", change(List.of(new UseForm("mới", true)), null, null)));
    }

    @Test
    @DisplayName("SCH-6: loại cạnh cần đủ hai đầu; loại cha thì không có gì cả")
    void edgeEnds() {
        run(BASE);
        bad("loại đỉnh nguồn 'máy'", () -> run("schema.edgeLabel('dùng').link('máy', 'người').create()"));
        bad("loại đỉnh đích 'máy'", () -> run("schema.edgeLabel('dùng').link('người', 'máy').create()"));
        bad("chỉ để gom", () -> run("schema.edgeLabel('cha').asBase().link('người', 'người').create()"));
        bad(
                "Chưa có loại cạnh cha",
                () -> run("schema.edgeLabel('con').withBase('quen').link('người', 'người').create()"));
        run("""
                schema.edgeLabel('cha').asBase().create()
                schema.edgeLabel('con').withBase('cha').link('người', 'người').create()
                """);
        Schema schema = draft.schema();
        assertThat(schema.family(schema.edgeLabel("cha")))
                .extracting(EdgeLabel::name)
                .containsExactly("con");
    }

    @Test
    @DisplayName("SCH-7: nối nhiều lần thì phải có khóa sắp xếp")
    void sortKeys() {
        run(BASE);
        bad("phải có khóa sắp xếp", () -> run("schema.edgeLabel('gọi').link('người','người').multiTimes().create()"));
        bad(
                "không có khóa sắp xếp",
                () -> run(
                        "schema.edgeLabel('gọi').link('người','người').properties('ngày').sortKeys('ngày').create()"));
        run("schema.edgeLabel('gọi').link('người','người').multiTimes().properties('ngày').sortKeys('ngày').create()");
        assertThat(draft.schema().edgeLabel("gọi").sortKeys()).containsExactly("ngày");
    }

    @Test
    @DisplayName("SCH-8: không xóa được loại đang có loại khác dùng")
    void labelInUse() {
        run(BASE + """
                schema.edgeLabel('cha').asBase().create();
                schema.edgeLabel('con').withBase('cha').link('người', 'người').create();
                """);
        bad("đang được loại cạnh 'quen' dùng", () -> draft.removeVertexLabel("người"));
        bad("còn loại con", () -> draft.removeEdgeLabel("cha"));
        draft.removeEdgeLabel("con");
        draft.removeEdgeLabel("cha");
        draft.removeEdgeLabel("quen");
        draft.removeVertexLabel("người");
        assertThat(draft.schema().vertexLabels()).isEmpty();
        assertThat(draft.events()).hasSize(3).allMatch(LabelRemoved.class::isInstance);
        refused(ErrorCode.CONFLICT, "đang được dọn", () -> run("schema.vertexLabel('người').create()"));
        refused(ErrorCode.NOT_FOUND, "Chưa khai báo", () -> draft.removeVertexLabel("người"));
    }

    @Test
    @DisplayName("SCH-9: chỉ mục phải hợp với thuộc tính")
    void indexes() {
        run(BASE);
        String on = "schema.indexLabel('i').onV('người').by(%s).%s().create()";
        bad("BLOB", () -> run(on.formatted("'ảnh'", "secondary")));
        bad("đứng một mình", () -> run(on.formatted("'tên','thẻ'", "secondary")));
        bad("số hoặc ngày", () -> run(on.formatted("'tên'", "range")));
        bad("đúng một thuộc tính", () -> run(on.formatted("'tuổi','ngày'", "range")));
        bad("từ hai thuộc tính", () -> run(on.formatted("'tuổi'", "shard")));
        bad("cuối là số hoặc ngày", () -> run(on.formatted("'tuổi','tên'", "shard")));
        bad("kiểu TEXT", () -> run(on.formatted("'tuổi'", "search")));
        bad("một giá trị", () -> run(on.formatted("'thẻ'", "unique")));
        bad("không có thuộc tính", () -> run(on.formatted("'lạ'", "secondary")));
        bad("bị lặp", () -> run(on.formatted("'tên','tên'", "secondary")));
        run("""
                schema.indexLabel('a').onV('người').by('thẻ').secondary().create();
                schema.indexLabel('b').onV('người').by('tuổi').range().create();
                schema.indexLabel('c').onV('người').by('tên','tuổi').shard().create();
                schema.indexLabel('d').onV('người').by('tên').search().create();
                schema.indexLabel('e').onV('người').by('tên','tuổi').unique().create();
                """);
        refused(
                ErrorCode.CONFLICT,
                "Đã có chỉ mục",
                () -> run("schema.indexLabel('a').onE('quen').by('ngày').create()"));
    }

    @Test
    @DisplayName("Vòng đời chỉ mục: dựng cho loại đã có, dùng ngay cho loại mới, dựng lại khi lỗi")
    void indexLife() {
        run(BASE + "schema.indexLabel('mới').onV('người').by('tuổi').range().create()");
        assertThat(index("mới").status()).isEqualTo(Status.CREATED);
        assertThat(draft.events()).isEmpty();
        save();
        draft.changeVertexLabel(
                "người",
                change(null, List.of(new IndexForm("sau", Index.Type.SECONDARY, List.of("tên"), null, null)), null));
        Index later = index("sau");
        assertThat(later.status()).isEqualTo(Status.CREATING);
        assertThat(draft.events()).singleElement().isInstanceOf(IndexAdded.class);
        save();
        draft.finishIndexBuild(later.id(), false);
        assertThat(index("sau").status()).isEqualTo(Status.INVALID);
        draft.rebuildIndex("sau");
        draft.finishIndexBuild(later.id(), true);
        assertThat(index("sau").status()).isEqualTo(Status.CREATED);
        draft.rebuildIndex("sau");
        assertThat(index("sau").status()).isEqualTo(Status.CREATING);
        bad("đang được dựng rồi", () -> draft.rebuildIndex("sau"));
        draft.finishIndexBuild(later.id(), true);
        draft.rebuildIndex("mới");
        draft.rebuildIndex("sau");
        assertThat(draft.schema().vertexLabel("người").propertyIndexes())
                .extracting(Index::status)
                .containsOnly(Status.CREATING);
        draft.finishIndexBuild(index("mới").id(), true);
        draft.changeVertexLabel("người", change(null, null, List.of("sau")));
        draft.finishIndexBuild(later.id(), true);
        assertThat(index("sau").status()).isEqualTo(Status.DELETING);
        draft.dropIndex(later.id());
        assertThat(draft.schema().vertexLabel("người").propertyIndexes())
                .extracting(Index::name)
                .containsExactly("mới");
    }

    @Test
    @DisplayName("Số hiệu không được cấp lại sau khi xóa")
    void numbersAreNeverReused() {
        run(BASE);
        draft.removeEdgeLabel("quen");
        draft.dropLabel(draft.schema().edgeLabel(1));
        run("schema.edgeLabel('quen').link('người', 'người').create()");
        assertThat(draft.schema().edgeLabel("quen").id()).isEqualTo(2);
    }

    @Test
    @DisplayName("SCH-17: số hiệu sắp cấp mà đã có chủ thì từ chối, không ghi đè lên khai báo đang có")
    void numberAlreadyTaken() {
        run(BASE);
        draft = draft(draft.schema(), new SchemaCounter(1L, 0, 0, 0, 0));
        refused(ErrorCode.CONFLICT, "Số hiệu 1 đã có chủ", () -> run("schema.propertyKey('mới').create()"));
        refused(
                ErrorCode.CONFLICT,
                "Số hiệu 1 đã có chủ",
                () -> run("schema.vertexLabel('mới').useAutomaticId().create()"));
    }

    @Test
    @DisplayName("SCH-12: thời hạn sống không âm, mốc tính là thuộc tính ngày")
    void ttl() {
        run(BASE);
        bad("số âm", () -> run("schema.vertexLabel('a').ttl(-1).create()"));
        bad("kiểu DATE", () -> run("schema.vertexLabel('a').properties('tên').ttl(1000).ttlStartTime('tên').create()"));
        run("schema.vertexLabel('a').properties('ngày').ttl(1000L).ttlStartTime('ngày').create()");
        assertThat(draft.schema().vertexLabel("a").ttl()).isEqualTo(1000);
    }

    @Test
    @DisplayName("SCH-13: thuộc tính, loại và chỉ mục mang được thông tin tự đặt; giá trị mặc định phải đúng kiểu")
    void userData() {
        run(BASE + """
                schema.propertyKey('hạng').asInt().userdata('~default_value', 3).userdata('nguồn', "sổ 'cũ'").create();
                schema.vertexLabel('xe').properties('hạng').nullableKeys('hạng').userdata('màu', 'đỏ').create();
                schema.indexLabel('theo_hạng').onV('xe').by('hạng').range().userdata('mới', true).create();
                """);
        assertThat(draft.schema().property("hạng").userData())
                .isEqualTo(Map.of("~default_value", 3L, "nguồn", "sổ 'cũ'"));
        assertThat(draft.schema().defaults(draft.schema().vertexLabel("xe"))).isEqualTo(Map.of("hạng", 3));
        assertThat(draft.schema().defaults(draft.schema().vertexLabel("người"))).isEmpty();
        draft.changeVertexLabel(
                "xe", new ChangeForm(null, null, null, null, null, null, null, Map.of("bánh", 4), List.of("màu")));
        draft.changePropertyKey("hạng", new ChangePropertyForm(Map.of("~default_value", "5"), List.of("nguồn")));
        assertThat(draft.schema().vertexLabel("xe").userData()).isEqualTo(Map.of("bánh", 4));
        assertThat(draft.schema().defaults(draft.schema().vertexLabel("xe"))).isEqualTo(Map.of("hạng", 5));
        assertThat(draft.schema().vertexLabel("xe").propertyIndexes().getFirst().userData())
                .isEqualTo(Map.of("mới", true));
        bad(
                "phải là số nguyên không quá 2,1 tỷ (INT)",
                () -> draft.changePropertyKey(
                        "hạng", new ChangePropertyForm(Map.of("~default_value", "cao"), List.of())));
        bad(
                "phải là số nguyên không quá 2,1 tỷ (INT)",
                () -> run("schema.propertyKey('x').asInt().userdata('~default_value', 'cao').create()"));
        bad("dài quá", () -> draft.addPropertyKey(property("dài", Map.of("a", "x".repeat(10_001)))));
        refused(
                ErrorCode.NOT_FOUND,
                "Chưa khai báo thuộc tính",
                () -> draft.changePropertyKey("lạ", new ChangePropertyForm(Map.of(), List.of())));
    }

    @Test
    @DisplayName("SCH-14: cách gộp phải hợp với kiểu của thuộc tính")
    void aggregates() {
        run("""
                schema.propertyKey('tổng').asLong().calcSum().create();
                schema.propertyKey('lần đầu').asDate().calcMin().create();
                schema.propertyKey('thẻ').valueSet().calcSet().create();
                schema.vertexLabel('khách').properties('tổng', 'thẻ').create();
                """);
        assertThat(draft.schema().aggregates(draft.schema().vertexLabel("khách")))
                .isEqualTo(Map.of("tổng", AggregateType.SUM, "thẻ", AggregateType.SET));
        for (String wrong : List.of(
                "asText().calcSum()",
                "asDate().calcSum()",
                "asBoolean().calcMax()",
                "calcSet()",
                "valueList().calcSet()",
                "asInt().valueList().calcSum()")) {
            bad("không gộp theo cách", () -> run("schema.propertyKey('x')." + wrong + ".create()"));
        }
    }

    @Test
    @DisplayName(
            "SCH-15: thuộc tính bắt buộc đổi được thành để trống được, trừ thuộc tính tạo nên ID; thời hạn đổi được")
    void loosen() {
        run(BASE + "schema.vertexLabel('phim').properties('tên', 'ngày').primaryKeys('tên').create()");
        draft.changeVertexLabel(
                "phim", new ChangeForm(null, null, null, null, List.of("ngày"), 5000L, "ngày", null, null));
        assertThat(draft.schema()
                        .vertexLabel("phim")
                        .property("ngày")
                        .orElseThrow()
                        .nullable())
                .isTrue();
        assertThat(draft.schema().vertexLabel("phim").ttl()).isEqualTo(5000);
        assertThat(draft.schema().vertexLabel("phim").ttlStartTime()).isEqualTo("ngày");
        bad(
                "tạo nên ID",
                () -> draft.changeVertexLabel(
                        "phim", new ChangeForm(null, null, null, null, List.of("tên"), null, null, null, null)));
        bad(
                "số âm",
                () -> draft.changeVertexLabel(
                        "phim", new ChangeForm(null, null, null, null, null, -1L, null, null, null)));
        assertThat(draft.schema().vertexLabel("phim").ttl()).isEqualTo(5000);
    }

    @Test
    @DisplayName("SCH-16: chỉ mục thừa thì bị từ chối; chỉ mục mới làm được việc của chỉ mục cũ thì chỉ mục cũ tự bỏ")
    void redundantIndexes() {
        run(BASE);
        String on = "schema.indexLabel('%s').onV('người').by(%s).%s().create()";
        run(on.formatted("tên", "'tên'", "secondary"));
        bad("đã làm được việc của nó", () -> run(on.formatted("lặp", "'tên'", "secondary")));
        save();
        run(on.formatted("tên_tuổi", "'tên','tuổi'", "secondary"));
        assertThat(index("tên").status()).isEqualTo(Status.DELETING);
        run(on.formatted("ghép", "'tên','tuổi','ngày'", "shard"));
        assertThat(index("tên_tuổi").status()).isEqualTo(Status.DELETING);
        bad("chỉ mục 'ghép' đã làm được", () -> run(on.formatted("lặp", "'tên','tuổi'", "secondary")));
        // Bắt đầu bằng thuộc tính khác, hoặc tìm theo cách khác, thì không thay cho nhau được.
        run(on.formatted("tuổi_tên", "'tuổi','tên'", "secondary"));
        run(on.formatted("tìm", "'tên'", "search"));
        run(on.formatted("khoảng", "'tuổi'", "range"));
        run(on.formatted("một", "'tên','tuổi'", "unique"));
        bad("chỉ mục 'một' đã làm được", () -> run(on.formatted("lặp", "'tên','tuổi','ngày'", "unique")));
        run(on.formatted("chặt", "'tên'", "unique"));
        assertThat(draft.schema().vertexLabel("người").propertyIndexes())
                .filteredOn(index -> index.status() != Status.DELETING)
                .extracting(Index::name)
                .containsExactly("ghép", "tuổi_tên", "tìm", "khoảng", "chặt");
    }

    @Test
    @DisplayName("Thêm chỉ mục mà chưa dựng thì phải dựng lại mới dùng được, trừ khi loại đó chưa có gì")
    void indexNotBuiltYet() {
        run(BASE + "schema.indexLabel('mới').onV('người').by('tên').secondary().rebuild(false).create()");
        assertThat(index("mới").status()).isEqualTo(Status.CREATED);
        save();
        run("schema.indexLabel('sau').onV('người').by('tuổi').range().rebuild(false).create()");
        assertThat(index("sau").status()).isEqualTo(Status.INVALID);
        assertThat(draft.events()).isEmpty();
        draft.rebuildIndex("sau");
        assertThat(index("sau").status()).isEqualTo(Status.CREATING);
    }

    @Test
    @DisplayName("Xuất câu lệnh rồi chạy lại trên schema trống thì được đúng schema cũ")
    void scriptRoundTrip() {
        run(BASE + """
                graph.schema().propertyKey("có 'nháy' \\\\d").asDouble().valueList().create()
                graph.schema().vertexLabel("máy").useCustomizeUuidId().enableLabelIndex(false).ttl(86400000).create()
                /* loại cha
                   và loại con */
                graph.schema().edgeLabel("cha").asBase().ifNotExist().create() // chú thích
                graph.schema().edgeLabel("con").withBase("cha").sourceLabel("người").targetLabel("máy")
                    .properties("ngày", "tuổi").multiTimes().sortKeys("ngày").nullableKeys("tuổi").create()
                graph.schema().indexLabel("theo_tuổi").onE("con").by("tuổi").range().create()
                graph.schema().indexLabel("tìm_tên").onV("người").by("tên").search().userdata('ghi chú', 'a\\\\b\\nc').create()
                graph.schema().propertyKey("điểm").asInt().calcMax().userdata("~default_value", 7).create()
                """.replace(" \\\\d", ""));
        String script = SchemaScriptWriter.write(draft.schema());
        SchemaDraft copy = draft(new Schema(0, List.of(), List.of(), List.of()), new SchemaCounter(1L, 0, 0, 0, 0));
        SchemaScript.run(script, copy);
        assertThat(SchemaScriptWriter.write(copy.schema())).isEqualTo(script);
        assertThat(copy.schema().property("có 'nháy'").cardinality()).isEqualTo(PropertyKey.Cardinality.LIST);
        assertThat(copy.schema().edgeLabel("con"))
                .usingRecursiveComparison()
                .ignoringFieldsMatchingRegexes(".*createTime", ".*id")
                .isEqualTo(draft.schema().edgeLabel("con"));
        assertThat(copy.schema().vertexLabel("máy").ttl()).isEqualTo(86_400_000);
        assertThat(copy.schema().property("điểm"))
                .usingRecursiveComparison()
                .ignoringFields("createTime", "id")
                .isEqualTo(draft.schema().property("điểm"));
        assertThat(script).contains("userdata('ghi chú', 'a\\\\b\\nc')");
        SchemaScript.run(script, copy);
        assertThat(SchemaScriptWriter.write(copy.schema())).isEqualTo(script);
    }

    @Test
    @DisplayName("SCH-19: câu lệnh sửa và xóa: append() thêm vào thứ đang có, eliminate() "
            + "bỏ thông tin tự đặt, remove() xóa hẳn")
    void scriptChanges() {
        run("""
                schema.propertyKey('mã').asText().create()
                schema.propertyKey('tên').asText().create()
                schema.propertyKey('tuổi').asInt().create()
                schema.vertexLabel('khách').usePrimaryKeyId().primaryKeys('mã').properties('mã', 'tên').displayFields('tên').userdata('nguồn', 'crm').create()
                schema.edgeLabel('quen').link('khách', 'khách').create()
                schema.vertexLabel('khách').properties('tuổi').nullableKeys('tuổi', 'tên').ttl(1000).userdata('chủ', 'Lan').append()
                schema.edgeLabel('quen').properties('tên').nullableKeys('tên').append()
                schema.propertyKey('tuổi').userdata('đơn vị', 'năm').append()
                """);
        VertexLabel customer = draft.schema().vertexLabel("khách");
        assertThat(customer.properties()).extracting(Property::name).containsExactly("mã", "tên", "tuổi");
        assertThat(customer.properties()).extracting(Property::nullable).containsExactly(false, true, true);
        assertThat(customer.ttl()).isEqualTo(1000);
        assertThat(customer.displayFields()).containsExactly("tên");
        assertThat(customer.userData()).isEqualTo(Map.of("nguồn", "crm", "chủ", "Lan"));
        assertThat(draft.schema().edgeLabel("quen").property("tên")).isPresent();
        assertThat(draft.schema().property("tuổi").userData()).containsEntry("đơn vị", "năm");
        assertThat(SchemaScriptWriter.write(draft.schema())).contains(".displayFields('tên')");

        run("schema.vertexLabel('khách').userdata('nguồn', '').eliminate(); "
                + "schema.propertyKey('tuổi').userdata('đơn vị').eliminate()");
        assertThat(draft.schema().vertexLabel("khách").userData()).isEqualTo(Map.of("chủ", "Lan"));
        assertThat(draft.schema().property("tuổi").userData()).isEmpty();

        run("schema.edgeLabel('quen').remove()");
        assertThat(draft.hasEdgeLabel("quen")).isFalse();
        bad("đang được loại", () -> run("schema.propertyKey('mã').remove()"));
        bad("Dòng 1: ", () -> run("schema.vertexLabel('khách').properties('mã').nullableKeys('mã').append()"));
        bad("không hiểu lệnh asText()", () -> run("schema.propertyKey('tên').asText().append()"));
        bad("không hiểu lệnh userdata()", () -> run("schema.propertyKey('tên').userdata('a', 'b').remove()"));
        bad("không hiểu lệnh indexLabel()", () -> run("schema.indexLabel('a').userdata('a', 'b').append()"));
    }

    @Test
    @DisplayName("Câu lệnh sai thì báo đúng dòng, và không chạy được mã nào khác")
    void scriptErrors() {
        refused(
                ErrorCode.CONFLICT,
                "Dòng 2: ",
                () -> run("schema.propertyKey('a').create();\nschema.propertyKey('a').create();"));
        bad(
                "Dòng 1: lệnh phải kết thúc bằng create(), append(), eliminate() hoặc remove()",
                () -> run("schema.propertyKey('b').asText()"));
        bad("lệnh phải kết thúc bằng", () -> run("schema.propertyKey('b')"));
        bad("không hiểu lệnh asHuge()", () -> run("schema.propertyKey('b').asHuge().create()"));
        bad("cần 'schema'", () -> run("System.exit(0)"));
        bad("Dòng 1: không hiểu", () -> run("schema.propertyKey('b).create()"));
        bad("thiếu phần cuối", () -> run("schema.propertyKey('b'"));
        bad("Chưa có câu lệnh", () -> run("  "));
        bad("không nằm trong properties()", () -> run("schema.vertexLabel('v').nullableKeys('x').create()"));
    }

    private Index index(String name) {
        return draft.schema().vertexLabel("người").propertyIndexes().stream()
                .filter(index -> index.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
