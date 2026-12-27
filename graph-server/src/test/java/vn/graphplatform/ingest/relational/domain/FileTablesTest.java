package vn.graphplatform.ingest.relational.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.ingest.connector.DatabaseTable.Column;
import vn.graphplatform.ingest.connector.DatabaseTable.ForeignKey;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.relational.application.FileImportService;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Link;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.TablePlan;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.ingest.relational.domain.FileProfile.Input;
import vn.graphplatform.ingest.relational.domain.FileTables.InspectedFile;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;

class FileTablesTest {
    private static final Input PEOPLE = file("người", "mã người,họ tên,ngày sinh,lương,mã quản lý,mã nơi ở", """
            NG01,Nguyễn Văn An,1990-01-31,1.5,,HN
            NG02,Trần Thị Bình,1992-02-01,2,NG01,HN
            NG03,Lê Cường,1988-12-31,3.25,NG01,DN
            """);
    private static final Input PLACES = file("địa phương", "mã,tên", "HN,Hà Nội\nDN,Đà Nẵng\nHCM,TP Hồ Chí Minh\n");

    private static final Schema EMPTY = new Schema(0, List.of(), List.of(), List.of());

    private static Input file(String name, String header, String rows) {
        return file(name, ",", header, rows);
    }

    private static Input file(String name, String delimiter, String header, String rows) {
        byte[] all = (header + "\n" + rows).getBytes(StandardCharsets.UTF_8);
        Format format = new Format(Format.Kind.CSV, null, delimiter, true, true, null);
        return new Input(name, () -> format.read(new ByteArrayInputStream(all), all.length, 0, Long.MAX_VALUE));
    }

    private static Map<String, InspectedFile> inspect(Input... files) {
        return FileTables.inspect(Arrays.asList(files), Map.of()).stream()
                .collect(Collectors.toMap(file -> file.table().name().table(), file -> file));
    }

    /** Mối nối máy thấy, viết gọn: cột → file.khóa, khớp mấy trên mấy giá trị. */
    private static List<String> seen(InspectedFile file) {
        return file.table().foreignKeys().stream()
                .map(link -> "%s → %s.%s %d/%d"
                        .formatted(
                                link.columns().getFirst(),
                                link.target(),
                                link.targetColumns().getFirst(),
                                link.evidence().matched(),
                                link.evidence().checked()))
                .toList();
    }

    private static DatabasePlan propose(List<InspectedFile> files, boolean acceptSuggestions) {
        return GraphPlanner.propose(
                files.stream().map(InspectedFile::table).toList(), EMPTY, Map.of(), acceptSuggestions);
    }

    private static DataType type(InspectedFile file, String column) {
        return file.table().columns().stream()
                .filter(one -> one.name().equals(column))
                .map(Column::type)
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("ING-14: nhận ra khóa của từng file, cột nào trỏ sang file nào, kể cả trỏ về chính file ấy")
    void findsKeysAndLinks() {
        Map<String, InspectedFile> found = inspect(PEOPLE, PLACES);
        assertThat(found.get("người").table().primaryKey()).containsExactly("mã người");
        assertThat(seen(found.get("người")))
                .containsExactly("mã quản lý → người.mã người 1/1", "mã nơi ở → địa phương.mã 2/2");
        assertThat(found.get("người").table().foreignKeys())
                .as("không ai khai báo, chỉ là máy thấy")
                .noneMatch(ForeignKey::declared);
        assertThat(found.get("địa phương").table().foreignKeys()).isEmpty();
        assertThat(found.get("người").table().columns())
                .extracting(Column::type)
                .containsExactly(
                        DataType.TEXT, DataType.TEXT, DataType.DATE, DataType.DOUBLE, DataType.TEXT, DataType.TEXT);
    }

    @Test
    @DisplayName("ING-14: file toàn quan hệ thì khóa là hai đầu, một cặp có nhiều dòng thì thêm cột phân biệt; "
            + "không có cột nào như vậy thì không có khóa")
    void findsPairs() {
        Map<String, InspectedFile> found = inspect(
                PEOPLE,
                file("quen", "mã người 1,mã người 2,từ năm", "NG01,NG02,2010\nNG02,NG03,2010\n"),
                file(
                        "chuyển tiền",
                        "người gửi,người nhận,lúc,số tiền",
                        "NG01,NG02,2026-01-01 08:00:00,5\nNG01,NG02,2026-01-02 "
                                + "08:00:00,5\nNG03,NG02,2026-01-01 08:00:00,7\n"),
                file("nhắc tới", "người viết,người được nhắc", "NG01,NG02\nNG01,NG02\n"));
        assertThat(found.get("quen").table().primaryKey()).containsExactly("mã người 1", "mã người 2");
        assertThat(found.get("chuyển tiền").table().primaryKey()).containsExactly("người gửi", "người nhận", "lúc");
        assertThat(found.get("nhắc tới").table().primaryKey()).isEmpty();
        assertThat(found.values().stream()
                        .filter(file -> !file.table().name().table().equals("người")))
                .allMatch(file -> file.table().foreignKeys().size() == 2);
    }

    @Test
    @DisplayName("ING-14: file không khai báo quan hệ nên máy chỉ gợi ý kèm số liệu; người "
            + "dùng đồng ý thì gợi ý mới thành quan hệ")
    void suggestsButDoesNotDecide() {
        List<InspectedFile> files = FileTables.inspect(
                List.of(
                        PEOPLE,
                        PLACES,
                        file("quen", "mã người 1,mã người 2,từ năm", "NG01,NG02,2010\nNG02,NG03,2010\n"),
                        file("sức khỏe", "mã người,nhóm máu", "NG01,A\nNG02,B\nNG03,O\n")),
                Map.of());
        DatabasePlan careful = propose(files, false);
        assertThat(careful.tables()).extracting(TablePlan::use).containsOnly(Use.VERTEX);
        assertThat(careful.tables())
                .flatExtracting(TablePlan::links)
                .hasSize(5)
                .allMatch(link -> !link.use() && link.evidence() != null);
        assertThat(script(careful, files))
                .as("chưa ai đồng ý thì không có loại cạnh nào")
                .doesNotContain("edgeLabel");

        DatabasePlan accepted = propose(files, true);
        assertThat(accepted.tables())
                .extracting(TablePlan::use)
                .containsExactly(Use.VERTEX, Use.VERTEX, Use.EDGE, Use.EXTEND);
        assertThat(accepted.tables()).flatExtracting(TablePlan::links).allMatch(Link::use);
        assertThat(script(accepted, files))
                .contains(
                        "schema.edgeLabel('quen').link('người', 'người')",
                        "schema.edgeLabel('mã_quản_lý').link('người', 'người')",
                        "schema.edgeLabel('mã_nơi_ở').link('người', 'địa_phương')");
    }

    private static String script(DatabasePlan plan, List<InspectedFile> files) {
        return PlanWriter.write(plan, files.stream().map(InspectedFile::table).toList(), EMPTY)
                .script();
    }

    @Test
    @DisplayName("ING-14: chọn khóa theo dữ liệu chứ không theo tên cột: họ tên không trùng chỉ là tình cờ, cột "
            + "mã cùng dáng mới là khóa; lương không trùng thì không phải")
    void choosesKeysFromTheData() {
        assertThat(key(file("a", "full name,ref,wage", "Ann Lee,X-1,10\nBob Ray,X-2,20\nCal Poe,X-3,30\n")))
                .containsExactly("ref");
        assertThat(key(file("b", "番号,名前", "1,佐藤\n2,鈴木\n3,高橋\n"))).containsExactly("番号");
        assertThat(key(file("c", "loại,lương", "A,10\nA,20\nB,30\n")))
                .as("thà để người dùng chọn")
                .isEmpty();
        InspectedFile people = inspect(PEOPLE).get("người");
        assertThat(people.table().columns())
                .filteredOn(Column::distinct)
                .extracting(Column::name)
                .as("các cột làm khóa được")
                .containsExactly("mã người", "họ tên");
    }

    private static List<String> key(Input input) {
        return inspect(input).values().iterator().next().table().primaryKey();
    }

    @Test
    @DisplayName(
            "ING-14: số thứ tự 1, 2, 3 trùng với mã của file khác chỉ là tình cờ, trừ khi tên cột gọi đúng tên file ấy")
    void plainNumbersNeedAName() {
        Map<String, InspectedFile> found = inspect(
                file("phòng", "id,tên", "1,Kỹ thuật\n2,Kế toán\n3,Nhân sự\n"),
                file("nhân viên", "id,tên,mã phòng,số con", "10,An,1,1\n11,Bình,2,2\n12,Cường,1,3\n"));
        assertThat(seen(found.get("nhân viên"))).containsExactly("mã phòng → phòng.id 2/2");
        assertThat(type(found.get("nhân viên"), "số con")).isEqualTo(DataType.LONG);
        assertThat(type(found.get("nhân viên"), "id")).as("khóa luôn là chữ").isEqualTo(DataType.TEXT);
        assertThat(type(found.get("nhân viên"), "mã phòng"))
                .as("chưa ai đồng ý nối thì vẫn là số")
                .isEqualTo(DataType.LONG);
    }

    @Test
    @DisplayName("ING-14: hai file cùng khóa thì hồ sơ trỏ tới người, không ngược lại; file khác cũng trỏ tới người")
    void prefersTheRoot() {
        Map<String, InspectedFile> found = inspect(
                file("sức khỏe", "mã người,nhóm máu", "NG01,A\nNG02,B\nNG03,O\n"),
                PEOPLE,
                file("đi khám", "mã khám,mã người", "K1,NG01\nK2,NG03\n"));
        assertThat(found.get("sức khỏe").table().primaryKey()).containsExactly("mã người");
        assertThat(seen(found.get("sức khỏe"))).containsExactly("mã người → người.mã người 3/3");
        assertThat(seen(found.get("người"))).containsExactly("mã quản lý → người.mã người 1/1");
        assertThat(seen(found.get("đi khám"))).containsExactly("mã người → người.mã người 2/2");
    }

    @Test
    @DisplayName("ING-14: đọc được ngày và số viết kiểu Việt Nam; mã có số 0 đứng đầu "
            + "thì giữ là chữ; cột trống hay lẫn lộn là chữ")
    void readsVietnameseWriting() {
        InspectedFile found = inspect(file("hóa đơn", ";", "mã;ngày;lúc;tiền;thuế;đã trả;ghi chú;lẫn", """
                0012;31/12/2026;1/2/2026 8:05;1.250.000;12,5;true;;1
                0013;1/1/2027;2/2/2026 18:30;990.000;8;false;;x
                """))
                .get("hóa đơn");
        assertThat(found.dateFormat()).isEqualTo("d/M/yyyy[ H:mm[:ss]]");
        assertThat(found.decimalComma()).isTrue();
        assertThat(found.table().columns())
                .extracting(Column::type)
                .containsExactly(
                        DataType.TEXT,
                        DataType.DATE,
                        DataType.DATE,
                        DataType.LONG,
                        DataType.DOUBLE,
                        DataType.BOOLEAN,
                        DataType.TEXT,
                        DataType.TEXT);
        // Đồ thị đã biết một cột là ngày thì cột ấy vẫn là ngày, dù lần này có ô ghi "chưa rõ". Quá nửa viết khác thì
        // là thứ khác.
        InspectedFile typos = inspect(
                        file("y", "mã,ngày,số,trống,chữ", "A,31/12/2026,1,,a\nB,chưa rõ,hai,,3\nC,1/2/2026,3,,c\n"))
                .get("y");
        assertThat(typos.dateFormat()).isEqualTo("d/M/yyyy[ H:mm[:ss]]");
        assertThat(typos.table().columns()).extracting(Column::type).containsOnly(DataType.TEXT);
        assertThat(typos.table().columns())
                .extracting(Column::nearly)
                .containsExactly(
                        Set.of(),
                        Set.of(DataType.DATE),
                        Set.of(DataType.LONG, DataType.DOUBLE),
                        Set.of(DataType.LONG, DataType.DOUBLE, DataType.BOOLEAN, DataType.DATE),
                        Set.of());
        InspectedFile mixed = inspect(file("x", "mã,ngày,ngày khác,tháng 13", "A,2026-01-31,31/01/2026,2026-13-01\n"))
                .get("x");
        assertThat(mixed.dateFormat()).isNull();
        assertThat(mixed.table().columns())
                .extracting(Column::type)
                .containsExactly(DataType.TEXT, DataType.DATE, DataType.TEXT, DataType.TEXT);
    }

    @Test
    @DisplayName("ING-14: file dài chỉ xem phần đầu, mã giống dáng và có gặp vài mã thật thì vẫn nối được; vài "
            + "dòng lặp không làm mất khóa")
    void looksAtTheStartOfLongFiles() {
        int many = FileProfile.ROWS_READ + 5_000;
        String people =
                IntStream.range(0, many).mapToObj(i -> "NG" + i + ",Người " + i).collect(Collectors.joining("\n"))
                        + "\n";
        String visits = IntStream.range(0, 3_000)
                        .mapToObj(i -> "K" + i + ",NG" + (many - 1 - i * 7))
                        .collect(Collectors.joining("\n"))
                + "\nK1,NG5\n";
        Map<String, InspectedFile> found =
                inspect(file("người", "mã người,tên", people), file("khám", "mã khám,mã người", visits));
        assertThat(found.get("khám").table().primaryKey()).containsExactly("mã khám");
        assertThat(found.get("khám").table().foreignKeys())
                .singleElement()
                .satisfies(link -> assertThat(link.evidence().partial()).isTrue());
    }

    @Test
    @DisplayName("ING-14: người dùng chọn lại khóa thì theo người dùng; chọn cột không "
            + "có, hoặc hai file cùng tên thì báo rõ")
    void obeysTheChosenKey() {
        List<Input> files = List.of(PEOPLE, PLACES);
        InspectedFile chosen =
                FileTables.inspect(files, Map.of("địa phương", List.of("tên"))).getLast();
        assertThat(chosen.table().primaryKey()).containsExactly("tên");
        assertThatThrownBy(() -> FileTables.inspect(files, Map.of("người", List.of("lạ"))))
                .hasMessageContaining("File 'người' không có cột đã chọn");
        assertThatThrownBy(() -> FileTables.inspect(List.of(PLACES, PLACES), Map.of()))
                .hasMessageContaining("Có hai file cùng tên 'địa phương'");
        assertThat(inspect(file("trống", "mã,tên", "")).get("trống").table().primaryKey())
                .isEmpty();
        assertThat(FileImportService.table("Cuộc gọi-2026.csv.gz")).isEqualTo("cuộc_gọi_2026");
        assertThat(FileImportService.table("Người")).isEqualTo("người");
    }
}
