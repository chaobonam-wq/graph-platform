package vn.graphplatform.ingest.relational;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.connector.H2Tables;
import vn.graphplatform.ingest.job.application.ImportService;
import vn.graphplatform.ingest.job.application.Sheets;
import vn.graphplatform.ingest.job.domain.ImportJob;
import vn.graphplatform.ingest.job.domain.ImportJob.Schedule;
import vn.graphplatform.ingest.job.domain.ImportRun;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.relational.domain.DatabasePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Link;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.TablePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.ingest.relational.domain.GraphPlanner;
import vn.graphplatform.ingest.relational.domain.PlanWriter;
import vn.graphplatform.support.AppTest;

/** Tạo ngẫu nhiên một cơ sở dữ liệu, dựng thành đồ thị, rồi so từng dòng, từng khóa ngoại với đồ thị. */
@AppTest
class RelationalImportTest {
    private static final List<String> TYPES =
            List.of("int", "bigint", "varchar(20)", "numeric(9, 2)", "date", "boolean");

    @Autowired
    Sheets sheets;

    @Autowired
    JsonMapper json;

    /** Một bảng ngẫu nhiên. @param references tên cột khóa ngoại → bảng ở đầu kia */
    private record Made(String name, List<String> key, Map<String, String> references) {}

    private static String value(Random random, String type) {
        return switch (type) {
            case "int", "bigint" -> "" + (random.nextInt(2_000_000) - 1_000_000);
            case "numeric(9, 2)" -> random.nextInt(1000) + "." + random.nextInt(1, 10);
            case "date" ->
                "date '20%02d-0%d-1%d'".formatted(random.nextInt(10, 27), random.nextInt(1, 10), random.nextInt(10));
            case "boolean" -> "" + random.nextBoolean();
            default -> "'chữ \"%d\", x'".formatted(random.nextInt(100_000));
        };
    }

    /** Vài bảng có khóa một cột trỏ lung tung vào nhau và vào chính mình, rồi vài bảng nối. */
    private static List<Made> fill(Statement statement, Random random) throws SQLException {
        List<Made> tables = new ArrayList<>();
        Map<String, List<String>> keys = new HashMap<>();
        Map<String, String> keyTypes = new HashMap<>();
        int count = random.nextInt(2, 6);
        for (int i = 0; i < count; i++) {
            String name = "bảng_" + (char) ('a' + i);
            String type = TYPES.get(random.nextInt(3));
            Set<String> ids = new HashSet<>();
            for (int rows = random.nextInt(40); ids.size() < rows; ) {
                ids.add(value(random, type));
            }
            keys.put(name, List.copyOf(ids));
            keyTypes.put(name, type);
        }
        List<String> names = List.copyOf(keys.keySet());
        for (String name : names) {
            Map<String, String> references = new TreeMap<>();
            for (int i = random.nextInt(4); i > 0; i--) {
                references.put("mã_nối_" + i, names.get(random.nextInt(count)));
            }
            List<String> others = IntStream.range(0, random.nextInt(4))
                    .mapToObj(_ -> TYPES.get(random.nextInt(TYPES.size())))
                    .toList();
            StringBuilder create =
                    new StringBuilder("create table \"" + name + "\" (\"mã\" " + keyTypes.get(name) + " primary key");
            references.forEach((column, target) ->
                    create.append(", \"").append(column).append("\" ").append(keyTypes.get(target)));
            for (int i = 0; i < others.size(); i++) {
                create.append(", \"cột_").append(i).append("\" ").append(others.get(i));
            }
            statement.execute(create + ")");
            for (String id : keys.get(name)) {
                List<String> row = new ArrayList<>(List.of(id));
                for (String target : references.values()) {
                    List<String> ends = keys.get(target);
                    row.add(ends.isEmpty() || random.nextInt(4) == 0 ? "null" : ends.get(random.nextInt(ends.size())));
                }
                for (String type : others) {
                    row.add(random.nextInt(4) == 0 ? "null" : value(random, type));
                }
                statement.execute("insert into \"" + name + "\" values (" + String.join(", ", row) + ")");
            }
            tables.add(new Made(name, List.of("mã"), references));
        }
        for (Made table : tables) {
            for (Map.Entry<String, String> reference : table.references().entrySet()) {
                statement.execute("alter table \"%s\" add foreign key (\"%s\") references \"%s\""
                        .formatted(table.name(), reference.getKey(), reference.getValue()));
            }
        }
        for (int i = random.nextInt(3); i > 0; i--) {
            String name = "nối_" + i;
            boolean many = random.nextBoolean();
            String from = names.get(random.nextInt(count));
            String to = names.get(random.nextInt(count));
            statement.execute(("create table \"%s\" (\"từ\" %s references \"%s\", \"tới\" %s references \"%s\", "
                            + "\"lần\" int not null, \"ghi_chú\" varchar(20), primary key (\"từ\", \"tới\"%s))")
                    .formatted(name, keyTypes.get(from), from, keyTypes.get(to), to, many ? ", \"lần\"" : ""));
            Set<String> pairs = new HashSet<>();
            if (!keys.get(from).isEmpty() && !keys.get(to).isEmpty()) {
                for (int rows = random.nextInt(60); rows > 0; rows--) {
                    String pair = keys.get(from)
                                    .get(random.nextInt(keys.get(from).size())) + ", "
                            + keys.get(to).get(random.nextInt(keys.get(to).size()));
                    int turn = random.nextInt(3);
                    if (pairs.add(many ? pair + turn : pair)) {
                        statement.execute("insert into \"%s\" values (%s, %d, %s)"
                                .formatted(name, pair, turn, value(random, "varchar(20)")));
                    }
                }
            }
            tables.add(new Made(
                    name, many ? List.of("từ", "tới", "lần") : List.of("từ", "tới"), Map.of("từ", from, "tới", to)));
        }
        return tables;
    }

    private static List<Map<String, String>> rows(Statement statement, String table) throws SQLException {
        List<Map<String, String>> rows = new ArrayList<>();
        try (ResultSet found = statement.executeQuery("select * from \"" + table + "\"")) {
            while (found.next()) {
                Map<String, String> row = new TreeMap<>();
                for (int i = 1; i <= found.getMetaData().getColumnCount(); i++) {
                    row.put(found.getMetaData().getColumnName(i), found.getString(i));
                }
                rows.add(row);
            }
        }
        return rows;
    }

    private static String cell(String text) {
        return text == null ? "" : "\"" + text.replace("\"", "\"\"") + "\"";
    }

    /** Dòng của bảng, kể cả tên cột, dưới dạng CSV. */
    private static String csv(DatabaseTable table, List<Map<String, String>> rows) {
        List<String> columns =
                table.columns().stream().map(DatabaseTable.Column::name).toList();
        return String.join(",", columns) + "\n"
                + rows.stream()
                        .map(row ->
                                columns.stream()
                                                .map(column -> cell(row.get(column)))
                                                .collect(Collectors.joining(",")) + "\n")
                        .collect(Collectors.joining());
    }

    private static String text(Object value) {
        String text = String.valueOf(value);
        if (text.matches("TRUE|FALSE")) {
            return text.toLowerCase(Locale.ROOT);
        }
        return text.matches("-?\\d+\\.\\d+") ? "" + Double.parseDouble(text) : text.replaceFirst("T00:00$", "");
    }

    /** Các thuộc tính có giá trị của một dòng, viết theo một kiểu để so được. */
    private static String properties(Map<String, ?> values) {
        return values.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> entry.getKey() + "=" + text(entry.getValue()))
                .sorted()
                .collect(Collectors.joining("; "));
    }

    @RepeatedTest(12)
    @DisplayName("ING-13: dựng một cơ sở dữ liệu bất kỳ, nhập các bảng theo thứ tự bất kỳ, thì mỗi dòng ra đúng "
            + "một đỉnh hoặc cạnh, mỗi khóa ngoại ra đúng một cạnh")
    void anyDatabase() throws SQLException {
        long seed = System.nanoTime();
        Random random = new Random(seed);
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
                Statement statement = connection.createStatement()) {
            List<Made> made = fill(statement, random);
            List<DatabaseTable> tables =
                    H2Tables.read(connection, made.stream().map(Made::name).toArray(String[]::new));
            Graph graph = sheets.lifecycle.create("DEFAULT", Sheets.name(), null, null);
            // Đi qua JSON như khi giao diện nhận đề xuất rồi gửi lại.
            DatabasePlan plan = json.readValue(
                    json.writeValueAsString(GraphPlanner.propose(tables, sheets.schemas.of(graph), Map.of(), false)),
                    DatabasePlan.class);
            PlanWriter.Result work = PlanWriter.write(plan, tables, sheets.schemas.of(graph));
            sheets.schemas.run(graph, work.script());
            Graph now = sheets.graphs.find(graph.id()).orElseThrow();
            List<Map.Entry<Name, Mapping>> jobs =
                    new ArrayList<>(work.mappings().entrySet());
            Collections.shuffle(jobs, random);
            Map<String, List<Map<String, String>>> rows = new HashMap<>();
            for (Made table : made) {
                rows.put(table.name(), rows(statement, table.name()));
            }
            for (Map.Entry<Name, Mapping> job : jobs) {
                DatabaseTable table = tables.stream()
                        .filter(one -> one.name().equals(job.getKey()))
                        .findFirst()
                        .orElseThrow();
                ImportJob saved = sheets.imports.save(
                        now,
                        null,
                        new ImportService.Form(
                                Sheets.name(),
                                sheets.csv(csv(table, rows.get(table.name().table())))
                                        .id(),
                                job.getValue(),
                                false,
                                Schedule.MANUAL,
                                null,
                                false));
                ImportRun run = sheets.succeed(now, saved);
                assertThat(run.rowsFailed())
                        .as("hạt giống %d, bảng %s, %s", seed, table.name(), sheets.broken(run))
                        .isZero();
            }
            for (Made table : made) {
                compare(now, table, plan, rows, seed);
            }
        }
    }

    private void compare(
            Graph graph, Made made, DatabasePlan plan, Map<String, List<Map<String, String>>> rows, long seed) {
        TablePlan table = plan.of(new Name("PUBLIC", made.name())).orElseThrow();
        String what = "hạt giống %d, bảng %s".formatted(seed, made.name());
        sheets.data.read(graph, view -> {
            if (table.use() == Use.EDGE) {
                assertThat(view.edges(Search.label(table.label()))
                                .map(edge ->
                                        edge.source() + " > " + edge.target() + " " + properties(edge.properties()))
                                .toList())
                        .as(what)
                        .containsExactlyInAnyOrderElementsOf(rows.get(made.name()).stream()
                                .map(row -> view.vertexId(made.references().get("từ"), List.of(row.get("từ"))) + " > "
                                        + view.vertexId(made.references().get("tới"), List.of(row.get("tới"))) + " "
                                        + properties(without(row, Set.of("từ", "tới"))))
                                .toList());
                return null;
            }
            assertThat(view.vertices(Search.label(table.label()))
                            .map(vertex -> own(vertex.properties()))
                            .toList())
                    .as(what)
                    .containsExactlyInAnyOrderElementsOf(rows.get(made.name()).stream()
                            .map(row ->
                                    properties(without(row, made.references().keySet())))
                            .toList());
            for (Link link : table.links()) {
                assertThat(view.edges(Search.label(link.label()))
                                .map(edge -> edge.source() + " > " + edge.target())
                                .toList())
                        .as(what + " " + link.columns())
                        .containsExactlyInAnyOrderElementsOf(rows.get(made.name()).stream()
                                .filter(row -> row.get(link.columns().getFirst()) != null)
                                .map(row -> {
                                    Object mine = view.vertexId(table.label(), List.of(row.get("mã")));
                                    Object other = view.vertexId(
                                            link.table(),
                                            List.of(row.get(link.columns().getFirst())));
                                    return link.inward() ? other + " > " + mine : mine + " > " + other;
                                })
                                .toList());
            }
            return null;
        });
    }

    /** Thuộc tính dùng chung cho cả đồ thị nên có khi phải thêm tên loại vào sau, so thì bỏ phần thêm ấy. */
    private static String own(Map<String, Object> values) {
        Map<String, Object> clean = new TreeMap<>();
        values.forEach((name, value) -> clean.put(name.replaceFirst("_bảng_[a-z]$", ""), value));
        return properties(clean);
    }

    private static Map<String, String> without(Map<String, String> row, Set<String> columns) {
        Map<String, String> rest = new TreeMap<>(row);
        rest.keySet().removeAll(columns);
        return rest;
    }
}
