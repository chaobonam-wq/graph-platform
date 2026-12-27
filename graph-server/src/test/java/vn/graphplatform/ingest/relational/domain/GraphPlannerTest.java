package vn.graphplatform.ingest.relational.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.connector.H2Tables;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Field;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Link;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Note;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Remark;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.TablePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.schema.domain.SchemaCounter;
import vn.graphplatform.schema.domain.SchemaDraft;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.script.SchemaScript;
import vn.graphplatform.schema.script.SchemaScriptWriter;
import vn.graphplatform.shared.error.DomainException;

class GraphPlannerTest {
    private static final Schema EMPTY = new Schema(0, List.of(), List.of(), List.of());
    private static final String COMPANY = """
            create table "phòng" ("mã phòng" int primary key, "tên phòng" varchar(50));
            create table "nhân_viên" (id bigint primary key, "họ_tên" varchar(50), "lương" numeric(12, 2), "mã_phòng" int, "mã_quản_lý" bigint,
              "ngày_vào" date, "đang_làm" boolean, "ảnh" blob, "thẻ" varchar(9) array);
            create table "dự_án" (id uuid primary key, name varchar(50), "người_duyệt" varchar(20));
            create table "tham_gia" ("nhân_viên_id" bigint, "dự_án_id" uuid, "vai_trò" varchar(20), primary key ("nhân_viên_id", "dự_án_id"));
            create table "chấm_công" ("nhân_viên_id" bigint, "dự_án_id" uuid, "ngày" date, "giờ" int, primary key ("nhân_viên_id", "dự_án_id", "ngày"));
            create table "ghi_chú" ("nhân_viên_id" bigint, "chữ" varchar(100));
            create table "quen" (a bigint, b bigint);
            alter table "nhân_viên" add unique ("họ_tên");
            alter table "nhân_viên" add foreign key ("mã_phòng") references "phòng";
            alter table "nhân_viên" add foreign key ("mã_quản_lý") references "nhân_viên";
            alter table "dự_án" add foreign key ("người_duyệt") references "nhân_viên" ("họ_tên");
            alter table "tham_gia" add foreign key ("nhân_viên_id") references "nhân_viên";
            alter table "tham_gia" add foreign key ("dự_án_id") references "dự_án";
            alter table "chấm_công" add foreign key ("nhân_viên_id") references "nhân_viên";
            alter table "chấm_công" add foreign key ("dự_án_id") references "dự_án";
            alter table "ghi_chú" add foreign key ("nhân_viên_id") references "nhân_viên";
            alter table "quen" add foreign key (a) references "nhân_viên";
            alter table "quen" add foreign key (b) references "nhân_viên";
            """;

    private static List<DatabaseTable> tables(String script, String... names) throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
                Statement statement = connection.createStatement()) {
            statement.execute(script);
            return H2Tables.read(connection, names);
        }
    }

    private static List<DatabaseTable> company() throws SQLException {
        return tables(COMPANY, "phòng", "nhân_viên", "dự_án", "tham_gia", "chấm_công", "ghi_chú", "quen");
    }

    private static TablePlan of(DatabasePlan plan, String table) {
        return plan.of(new Name("PUBLIC", table)).orElseThrow();
    }

    /** Đề xuất cho lần nhập đầu tiên từ cơ sở dữ liệu. */
    private static DatabasePlan propose(List<DatabaseTable> tables, Schema schema) {
        return GraphPlanner.propose(tables, schema, Map.of(), false);
    }

    /** Sửa một bảng của phương án, như người dùng làm trên màn hình. */
    private static DatabasePlan edit(DatabasePlan plan, String table, UnaryOperator<TablePlan> change) {
        return new DatabasePlan(plan.tables().stream()
                .map(one -> one.table().equals(table) ? change.apply(one) : one)
                .toList());
    }

    private static UnaryOperator<TablePlan> as(Use use, String label) {
        return old -> new TablePlan(
                old.schema(), old.table(), use, label, old.display(), old.fields(), old.links(), old.notes());
    }

    private static Schema run(Schema schema, String script) {
        long used = 1000L * schema.properties().size();
        SchemaDraft draft = new SchemaDraft(
                new Graph(1L, "DEFAULT", "thu", "thu", "", 1, true, false, Graph.Changes.OFF, "", LocalDateTime.now()),
                schema,
                new SchemaCounter(1L, used, used, used, used));
        if (!script.isEmpty()) {
            SchemaScript.run(script, draft);
        }
        return draft.schema();
    }

    @Test
    @DisplayName(
            "ING-13: bảng có khóa chính thành loại đỉnh, bảng chỉ để nối thành loại cạnh, khóa ngoại thành quan hệ")
    void proposes() throws SQLException {
        DatabasePlan plan = propose(company(), EMPTY);
        assertThat(plan.tables())
                .extracting(TablePlan::use)
                .containsExactly(Use.VERTEX, Use.VERTEX, Use.VERTEX, Use.EDGE, Use.EDGE, Use.SKIP, Use.EDGE);
        TablePlan staff = of(plan, "nhân_viên");
        assertThat(staff.links())
                .containsExactly(
                        new Link(List.of("mã_phòng"), "PUBLIC", "phòng", "mã_phòng", false, true),
                        new Link(List.of("mã_quản_lý"), "PUBLIC", "nhân_viên", "mã_quản_lý", false, true));
        assertThat(staff.display()).isEqualTo("họ_tên");
        assertThat(staff.fields())
                .filteredOn(field -> !field.use())
                .extracting(Field::column)
                .containsExactly("ảnh");
        assertThat(staff.notes()).containsExactly(new Note(Remark.NOT_IMPORTED, List.of("ảnh", "thẻ"), null));
        assertThat(of(plan, "phòng").label()).isEqualTo("phòng");
        assertThat(of(plan, "dự_án").links()).isEmpty();
        assertThat(of(plan, "dự_án").notes())
                .containsExactly(new Note(Remark.NOT_ON_KEY, List.of("người_duyệt"), "PUBLIC.nhân_viên"));
        assertThat(of(plan, "ghi_chú").notes()).extracting(Note::remark).containsExactly(Remark.NO_KEY);
        assertThat(of(plan, "quen").notes()).extracting(Note::remark).containsExactly(Remark.ROWS_MERGED);

        DatabasePlan alone = propose(company().subList(1, 2), EMPTY);
        assertThat(of(alone, "nhân_viên").notes())
                .contains(new Note(Remark.OUTSIDE, List.of("mã_phòng"), "PUBLIC.phòng"));
        assertThat(of(alone, "nhân_viên").links()).hasSize(1);
    }

    @Test
    @DisplayName("ING-13: quan hệ mang đúng tên cột, không thêm chữ, không dịch nghĩa, dù cột viết bằng tiếng nào")
    void keepsColumnNames() throws SQLException {
        DatabasePlan plan = propose(tables("""
                create table "khach_hang" ("ma_kh" int primary key, "ten" varchar(9));
                create table "ORDERS" (ID int primary key, "ma_kh" int, "shipped by" int, "配達" int);
                alter table "ORDERS" add foreign key ("ma_kh") references "khach_hang";
                alter table "ORDERS" add foreign key ("shipped by") references "khach_hang";
                alter table "ORDERS" add foreign key ("配達") references "khach_hang";
                """, "khach_hang", "ORDERS"), EMPTY);
        assertThat(of(plan, "ORDERS").links())
                .extracting(Link::label)
                .containsExactlyInAnyOrder("ma_kh", "shipped_by", "配達");
    }

    @Test
    @DisplayName("ING-13: dòng có mã riêng luôn là đối tượng; nó nối đủ hai dòng của cùng một bảng thì chỉ nhắc "
            + "là đổi thành quan hệ được")
    void rowsWithAnIdAreVertices() throws SQLException {
        String script = """
                create table "người" ("mã_người" int primary key, "tên" varchar(9));
                create table "đơn" ("mã_đơn" int primary key, "người_lập" int not null references "người", "người_duyệt" int %s references "người");
                """;
        TablePlan order = of(propose(tables(script.formatted(""), "người", "đơn"), EMPTY), "đơn");
        assertThat(order.use()).isEqualTo(Use.VERTEX);
        assertThat(order.links()).hasSize(2);
        assertThat(order.notes()).as("đơn chưa duyệt chỉ có một đầu").isEmpty();
        TablePlan full = of(propose(tables(script.formatted("not null"), "người", "đơn"), EMPTY), "đơn");
        assertThat(full.use()).isEqualTo(Use.VERTEX);
        assertThat(full.notes()).containsExactly(new Note(Remark.COULD_BE_EDGE, List.of(), "PUBLIC.người"));
    }

    @Test
    @DisplayName("ING-13: thả lại đúng bộ bảng cũ thì dùng lại mọi loại đã có, kể cả "
            + "loại phải mang tên dài và loại có mã riêng")
    void sameNamesAgain() throws SQLException {
        List<DatabaseTable> tables = tables("""
                create table "người" ("mã_người" int primary key, "tên" varchar(9));
                create table "điện_thoại" ("số" int primary key, "chủ" int);
                create table "tài_khoản" ("số_tk" int primary key, "chủ" int);
                create table "gọi_cho" ("mã_cuộc_gọi" int primary key, "từ_số" int not null, "tới_số" int not null);
                alter table "điện_thoại" add foreign key ("chủ") references "người";
                alter table "tài_khoản" add foreign key ("chủ") references "người";
                alter table "gọi_cho" add foreign key ("từ_số") references "điện_thoại";
                alter table "gọi_cho" add foreign key ("tới_số") references "điện_thoại";
                """, "người", "điện_thoại", "tài_khoản", "gọi_cho");
        DatabasePlan first = propose(tables, EMPTY);
        assertThat(of(first, "tài_khoản").links()).extracting(Link::label).containsExactly("chủ_tài_khoản");
        Schema schema = run(EMPTY, PlanWriter.write(first, tables, EMPTY).script());
        assertThat(propose(tables, schema)).isEqualTo(first);
    }

    @Test
    @DisplayName("ING-13: phương án thành cấu trúc đúng, cột đã thành quan hệ thì không lặp lại trong đỉnh; "
            + "dựng lại lần nữa thì không đổi gì")
    void writes() throws SQLException {
        List<DatabaseTable> tables = company();
        DatabasePlan plan = propose(tables, EMPTY);
        PlanWriter.Result work = PlanWriter.write(plan, tables, EMPTY);
        Schema schema = run(EMPTY, work.script());
        assertThat(SchemaScriptWriter.write(schema)).isEqualTo("""
                graph.schema().propertyKey('id').asLong().ifNotExist().create();
                graph.schema().propertyKey('họ_tên').asText().ifNotExist().create();
                graph.schema().propertyKey('lương').asDouble().ifNotExist().create();
                graph.schema().propertyKey('ngày_vào').asDate().ifNotExist().create();
                graph.schema().propertyKey('đang_làm').asBoolean().ifNotExist().create();
                graph.schema().propertyKey('id_dự_án').asUUID().ifNotExist().create();
                graph.schema().propertyKey('name').asText().ifNotExist().create();
                graph.schema().propertyKey('người_duyệt').asText().ifNotExist().create();
                graph.schema().propertyKey('mã_phòng').asLong().ifNotExist().create();
                graph.schema().propertyKey('tên_phòng').asText().ifNotExist().create();
                graph.schema().propertyKey('vai_trò').asText().ifNotExist().create();
                graph.schema().propertyKey('ngày').asDate().ifNotExist().create();
                graph.schema().propertyKey('giờ').asLong().ifNotExist().create();
                graph.schema().vertexLabel('nhân_viên').usePrimaryKeyId().properties('họ_tên', 'lương', 'ngày_vào', 'đang_làm', 'id').nullableKeys('họ_tên', 'lương', 'ngày_vào', 'đang_làm').primaryKeys('id').displayFields('họ_tên').ifNotExist().create();
                graph.schema().vertexLabel('dự_án').usePrimaryKeyId().properties('name', 'người_duyệt', 'id_dự_án').nullableKeys('name', 'người_duyệt').primaryKeys('id_dự_án').displayFields('name').ifNotExist().create();
                graph.schema().vertexLabel('phòng').usePrimaryKeyId().properties('tên_phòng', 'mã_phòng').nullableKeys('tên_phòng').primaryKeys('mã_phòng').displayFields('tên_phòng').ifNotExist().create();
                graph.schema().edgeLabel('mã_phòng').link('nhân_viên', 'phòng').ifNotExist().create();
                graph.schema().edgeLabel('mã_quản_lý').link('nhân_viên', 'nhân_viên').ifNotExist().create();
                graph.schema().edgeLabel('tham_gia').link('nhân_viên', 'dự_án').properties('vai_trò').nullableKeys('vai_trò').ifNotExist().create();
                graph.schema().edgeLabel('chấm_công').link('nhân_viên', 'dự_án').multiTimes().properties('ngày', 'giờ').nullableKeys('giờ').sortKeys('ngày').ifNotExist().create();
                graph.schema().edgeLabel('quen').link('nhân_viên', 'nhân_viên').ifNotExist().create();
                """);
        for (Mapping mapping : work.mappings().values()) {
            mapping.validate(schema);
        }
        assertThat(work.mappings().keySet())
                .extracting(Name::table)
                .containsExactly("nhân_viên", "dự_án", "phòng", "tham_gia", "chấm_công", "quen");

        DatabasePlan again = propose(tables, schema);
        assertThat(PlanWriter.write(again, tables, schema).script()).isEmpty();
    }

    @Test
    @DisplayName("ING-13: tên đã có trong đồ thị mà khác khóa hoặc nối kiểu khác thì tự đặt tên khác; bảng có "
            + "thêm cột thì loại cũ có thêm thuộc tính")
    void meetsAnExistingGraph() throws SQLException {
        Schema old = run(EMPTY, """
                schema.propertyKey('mã_phòng').asText().create()
                schema.propertyKey('tên').asText().create()
                schema.vertexLabel('phòng').primaryKeys('mã_phòng').properties('mã_phòng').create()
                schema.vertexLabel('nhân_viên').useCustomizeStringId().create()
                schema.edgeLabel('mã_phòng').link('phòng', 'phòng').create()
                """);
        List<DatabaseTable> tables = company().subList(0, 2);
        DatabasePlan plan = propose(tables, old);
        assertThat(of(plan, "phòng").label()).isEqualTo("phòng");
        assertThat(of(plan, "nhân_viên").label()).isEqualTo("nhân_viên_public");
        assertThat(of(plan, "nhân_viên").links()).extracting(Link::label).contains("mã_phòng_nhân_viên");
        Schema now = run(old, PlanWriter.write(plan, tables, old).script());
        assertThat(now.vertexLabel("phòng").properties()).hasSize(2);
        assertThat(now.vertexLabel("nhân_viên_public").primaryKeys()).containsExactly("id");
    }

    @Test
    @DisplayName("ING-13: người dùng đổi tên, bỏ mối nối, bỏ bảng, đổi bảng nối thành đỉnh "
            + "đều được; phương án sai thì nói rõ sai ở đâu")
    void edits() throws SQLException {
        List<DatabaseTable> tables = company();
        DatabasePlan plan = propose(tables, EMPTY);
        DatabasePlan changed = edit(edit(plan, "tham_gia", as(Use.VERTEX, "lượt tham gia")), "phòng", as(Use.SKIP, ""));
        PlanWriter.Result work = PlanWriter.write(changed, tables, EMPTY);
        Schema schema = run(EMPTY, work.script());
        assertThat(schema.vertexLabel("lượt_tham_gia").primaryKeys()).containsExactly("nhân_viên_id", "dự_án_id");
        assertThat(schema.edgeLabel("nhân_viên_id").targetLabel()).isEqualTo("nhân_viên");
        // Phòng không được nhập thì cột mã phòng ở lại trong nhân viên.
        assertThat(schema.vertexLabel("nhân_viên").property("mã_phòng")).isPresent();
        for (Mapping mapping : work.mappings().values()) {
            mapping.validate(schema);
        }

        refused(
                "Bảng 'PUBLIC.tham_gia' thành quan hệ thì phải nối đúng hai bảng",
                edit(plan, "dự_án", as(Use.SKIP, "")),
                tables);
        refused("Bảng 'PUBLIC.ghi_chú' không có khóa chính", edit(plan, "ghi_chú", as(Use.VERTEX, "ghi_chú")), tables);
        refused("Hai bảng cùng thành loại đỉnh 'phòng'", edit(plan, "dự_án", as(Use.VERTEX, "phòng")), tables);
        refused("chưa có tên loại đỉnh", edit(plan, "dự_án", as(Use.VERTEX, " /")), tables);
        refused("Hai mối nối cùng tên 'tham_gia'", edit(plan, "quen", as(Use.EDGE, "tham_gia")), tables);
        refused("không còn bảng 'PUBLIC.quen'", plan, tables.subList(0, 6));
        refused("Chưa có bảng nào", new DatabasePlan(null), tables);
        refused(
                "không khớp với khóa",
                edit(
                        plan,
                        "quen",
                        old -> new TablePlan(
                                old.schema(),
                                old.table(),
                                old.use(),
                                old.label(),
                                null,
                                null,
                                old.links().stream()
                                        .map(link -> new Link(
                                                List.of("lạ"), link.schema(), link.table(), link.label(), false, true))
                                        .toList(),
                                null)),
                tables);
    }

    @Test
    @DisplayName("ING-13: bảng có khóa chính cũng là khóa ngoại thì chỉ ghi thêm thông tin cho đỉnh của bảng "
            + "kia, mối nối còn lại đi từ đỉnh ấy")
    void extendsAVertex() throws SQLException {
        List<DatabaseTable> tables = tables("""
                create table "người" ("a" int, "b" int, "tên" varchar(50), "ghi_chú" varchar(50), primary key ("a", "b"));
                create table "bệnh_viện" (id int primary key, "tên" varchar(50));
                create table "sức_khỏe" ("b2" int, "a2" int, "nhóm_máu" varchar(3), "ghi_chú" int, "mã_bệnh_viện" int, primary key ("b2", "a2"));
                alter table "sức_khỏe" add foreign key ("a2", "b2") references "người" ("a", "b");
                alter table "sức_khỏe" add foreign key ("mã_bệnh_viện") references "bệnh_viện";
                """, "sức_khỏe", "người", "bệnh_viện");
        DatabasePlan plan = propose(tables, EMPTY);
        assertThat(plan.tables()).extracting(TablePlan::use).containsExactly(Use.EXTEND, Use.VERTEX, Use.VERTEX);
        assertThat(of(plan, "sức_khỏe").label()).isEqualTo("người");
        PlanWriter.Result work = PlanWriter.write(plan, tables, EMPTY);
        Schema schema = run(EMPTY, work.script());
        assertThat(schema.vertexLabels()).extracting(VertexLabel::name).containsExactly("người", "bệnh_viện");
        // Hai bảng cùng có cột ghi chú nhưng khác kiểu, nên phải là hai thuộc tính.
        assertThat(schema.vertexLabel("người").properties())
                .extracting(property -> property.name())
                .containsExactly("tên", "ghi_chú", "a", "b", "nhóm_máu", "ghi_chú_người");
        assertThat(schema.edgeLabel("mã_bệnh_viện").sourceLabel()).isEqualTo("người");
        Mapping mapping = work.mappings().get(new Name("PUBLIC", "sức_khỏe"));
        mapping.validate(schema);
        assertThat(mapping.vertices().getFirst().fields())
                .containsEntry("a", "a2")
                .containsEntry("b", "b2")
                .containsEntry("ghi_chú_người", "ghi_chú");
        assertThat(mapping.edges())
                .singleElement()
                .satisfies(edge -> assertThat(edge.source()).containsExactly("a2", "b2"));
        assertThat(PlanWriter.write(propose(tables, schema), tables, schema).script())
                .isEmpty();

        refused("chỉ ghi thêm thông tin cho bảng khác", edit(plan, "người", as(Use.SKIP, "")), tables);
        DatabasePlan apart = edit(plan, "sức_khỏe", as(Use.VERTEX, "hồ_sơ"));
        assertThat(run(EMPTY, PlanWriter.write(apart, tables, EMPTY).script()).vertexLabels())
                .hasSize(3);
    }

    /** Người dùng sửa phương án, dựng, rồi lần sau xin đề xuất lại với đúng những bảng ấy. */
    private static DatabasePlan proposeAgain(
            DatabasePlan edited, List<DatabaseTable> tables, List<DatabaseTable> tablesNow) {
        PlanWriter.Result written = PlanWriter.write(edited, tables, EMPTY);
        return GraphPlanner.propose(tablesNow, run(EMPTY, written.script()), written.mappings(), false);
    }

    private static UnaryOperator<TablePlan> withLinks(UnaryOperator<Link> change) {
        return old -> new TablePlan(
                old.schema(),
                old.table(),
                old.use(),
                old.label(),
                old.display(),
                old.fields(),
                old.links().stream().map(change).toList(),
                old.notes());
    }

    @Test
    @DisplayName("ING-13: lần nhập sau đề xuất đúng như người dùng đã chọn: tên, chiều, cột bỏ nối, bảng đổi "
            + "thành đỉnh hay thành quan hệ")
    void remembersChoices() throws SQLException {
        List<DatabaseTable> tables = company();
        DatabasePlan plan = propose(tables, EMPTY);
        plan = edit(plan, "phòng", as(Use.VERTEX, "Phòng ban"));
        plan = edit(plan, "tham_gia", as(Use.VERTEX, "lượt tham gia"));
        plan = edit(
                plan,
                "nhân_viên",
                withLinks(link -> new Link(
                        link.columns(),
                        link.schema(),
                        link.table(),
                        link.columns().contains("mã_phòng") ? "làm ở" : "quản lý",
                        link.columns().contains("mã_quản_lý"),
                        true)));
        DatabasePlan again = proposeAgain(plan, tables, tables);
        assertThat(again.tables())
                .extracting(TablePlan::use)
                .containsExactly(Use.VERTEX, Use.VERTEX, Use.VERTEX, Use.VERTEX, Use.EDGE, Use.SKIP, Use.EDGE);
        assertThat(of(again, "phòng").label()).isEqualTo("Phòng_ban");
        assertThat(of(again, "tham_gia").label()).isEqualTo("lượt_tham_gia");
        assertThat(of(again, "nhân_viên").links())
                .containsExactly(
                        new Link(List.of("mã_phòng"), "PUBLIC", "phòng", "làm_ở", false, true),
                        new Link(List.of("mã_quản_lý"), "PUBLIC", "nhân_viên", "quản_lý", true, true));

        DatabasePlan without = edit(
                plan,
                "nhân_viên",
                withLinks(link -> new Link(
                        link.columns(),
                        link.schema(),
                        link.table(),
                        link.label(),
                        link.inward(),
                        !link.columns().contains("mã_phòng"))));
        assertThat(of(proposeAgain(without, tables, tables), "nhân_viên").links())
                .extracting(Link::use)
                .as("đã bỏ thì vẫn bỏ")
                .containsExactly(false, true);
    }

    @Test
    @DisplayName("ING-13: kho dữ liệu không khai báo khóa ngoại thì không có quan hệ nào; người dùng tự thêm "
            + "thì dựng được, và lần sau vẫn nhớ")
    void linksAddedByHand() throws SQLException {
        String script = """
                create table "điện_thoại" ("số" varchar(9) primary key);
                create table "cuộc_gọi" ("mã" int primary key, "từ" varchar(9), "tới" varchar(9)%s);
                """;
        List<DatabaseTable> tables = tables(script.formatted(""), "điện_thoại", "cuộc_gọi");
        DatabasePlan plan = propose(tables, EMPTY);
        assertThat(plan.tables()).extracting(TablePlan::use).containsOnly(Use.VERTEX);
        assertThat(of(plan, "cuộc_gọi").links()).isEmpty();

        List<Link> ends = List.of(
                new Link(List.of("từ"), "PUBLIC", "điện_thoại", "từ", false, true),
                new Link(List.of("tới"), "PUBLIC", "điện_thoại", "tới", false, true));
        UnaryOperator<TablePlan> linked = old -> new TablePlan(
                old.schema(), old.table(), old.use(), old.label(), old.display(), old.fields(), ends, old.notes());
        DatabasePlan rows = edit(plan, "cuộc_gọi", linked);
        assertThat(of(proposeAgain(rows, tables, tables), "cuộc_gọi").links()).isEqualTo(ends);

        DatabasePlan calls = edit(rows, "cuộc_gọi", as(Use.EDGE, "gọi"));
        TablePlan again = of(
                proposeAgain(calls, tables, tables(script.formatted(", \"giây\" int"), "điện_thoại", "cuộc_gọi")),
                "cuộc_gọi");
        assertThat(again.use()).isEqualTo(Use.EDGE);
        assertThat(again.label()).isEqualTo("gọi");
        assertThat(again.links()).extracting(Link::columns).containsExactly(List.of("từ"), List.of("tới"));
        assertThat(again.fields()).extracting(Field::column).contains("giây");
    }

    @Test
    @DisplayName("ING-13: lần trước đổi chiều của một bảng quan hệ thì lần sau giữ chiều ấy")
    void remembersTurnedPairs() throws SQLException {
        List<DatabaseTable> tables = company();
        DatabasePlan turned = edit(
                propose(tables, EMPTY),
                "tham_gia",
                old -> new TablePlan(
                        old.schema(),
                        old.table(),
                        old.use(),
                        "có người",
                        old.display(),
                        old.fields(),
                        old.links().reversed(),
                        old.notes()));
        TablePlan again = of(proposeAgain(turned, tables, tables), "tham_gia");
        assertThat(again.label()).isEqualTo("có_người");
        assertThat(again.links()).extracting(Link::table).containsExactly("dự_án", "nhân_viên");
    }

    private static void refused(String message, DatabasePlan plan, List<DatabaseTable> tables) {
        assertThatThrownBy(() -> PlanWriter.write(plan, tables, EMPTY))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(message);
    }

    @Test
    @DisplayName("ING-13: chỉ dọn dấu mà đồ thị không nhận; so tên là so chữ với chữ, kể cả kiểu tiếng Anh và "
            + "kiểu toàn chữ hoa của Oracle")
    void names() {
        assertThat(GraphNaming.clean("ĐƠN HÀNG/2026")).isEqualTo("đơn_hàng_2026");
        assertThat(GraphNaming.clean("Đơn hàng")).isEqualTo("Đơn_hàng");
        assertThat(List.of("mã khách hàng", "MA_KHACH_HANG", "khachHangCu"))
                .allMatch(column -> GraphNaming.mentions(column, "khách hàng"));
        assertThat(List.of("customer_id", "customerId")).allMatch(column -> GraphNaming.mentions(column, "customers"));
        assertThat(List.of("ma_kh", "khách", "hàng khách"))
                .noneMatch(column -> GraphNaming.mentions(column, "khách hàng"));
        assertThat(List.of("họ tên", "FULL_NAME", "productName", "Tiêu đề", "title"))
                .allMatch(GraphNaming::isDisplayName);
        assertThat(List.of("tension", "chức vụ", "username")).noneMatch(GraphNaming::isDisplayName);
    }
}
