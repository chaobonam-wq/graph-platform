package vn.graphplatform.ingest.format;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.graphplatform.ingest.format.ExcelFile.Taken;

/** File thử được viết tay từng phần XML như Excel ghi ra: kiểu 0 là thường, 1 là ngày, 2 là tiền, 3 là ngày kèm giờ. */
class ExcelFileTest {
    private static final String SPACE = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String LINKS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String STYLES = """
            <styleSheet xmlns="%s"><numFmts count="3"><numFmt numFmtId="164" formatCode="[$-42A]d/m/yyyy;@"/><numFmt numFmtId="165" formatCode="#,##0\\ &quot;đồng&quot;"/>
            <numFmt numFmtId="166" formatCode="dd/mm/yyyy hh:mm"/></numFmts><cellXfs count="4"><xf numFmtId="0"/><xf numFmtId="164"/><xf numFmtId="165"/>
            <xf numFmtId="166"/></cellXfs></styleSheet>""".formatted(SPACE);

    @TempDir
    private Path directory;

    /** @param sheets tên trang và các dòng của nó; tên bắt đầu bằng dấu chấm là trang ẩn */
    private Path book(String... sheets) throws IOException {
        StringBuilder names = new StringBuilder();
        StringBuilder links = new StringBuilder();
        Path file = directory.resolve("thử.xlsx");
        try (OutputStream out = Files.newOutputStream(file);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < sheets.length; i += 2) {
                int id = i / 2 + 1;
                boolean hidden = sheets[i].startsWith(".");
                names.append("<sheet name=\"%s\" sheetId=\"%d\" r:id=\"rId%d\"%s/>"
                        .formatted(sheets[i], id, id, hidden ? " state=\"hidden\"" : ""));
                links.append("<Relationship Id=\"rId%d\" Type=\"%s/worksheet\" Target=\"worksheets/sheet%d.xml\"/>"
                        .formatted(id, LINKS, id));
                add(
                        zip,
                        "xl/worksheets/sheet" + id + ".xml",
                        "<worksheet xmlns=\"%s\"><sheetData>%s</sheetData></worksheet>"
                                .formatted(SPACE, sheets[i + 1]));
            }
            add(zip, "[Content_Types].xml", """
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                    <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                    <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/></Types>""");
            add(
                    zip,
                    "xl/workbook.xml",
                    "<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets>%s</sheets></workbook>"
                            .formatted(SPACE, LINKS, names));
            links.append("<Relationship Id=\"rId90\" Type=\"%s/styles\" Target=\"styles.xml\"/>".formatted(LINKS));
            links.append("<Relationship Id=\"rId91\" Type=\"%s/sharedStrings\" Target=\"sharedStrings.xml\"/>"
                    .formatted(LINKS));
            add(
                    zip,
                    "xl/_rels/workbook.xml.rels",
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" + links
                            + "</Relationships>");
            add(zip, "xl/styles.xml", STYLES);
            add(
                    zip,
                    "xl/sharedStrings.xml",
                    "<sst xmlns=\"%s\"><si><t>Nguyễn \"Út\", con</t></si></sst>".formatted(SPACE));
        }
        return file;
    }

    private static void add(ZipOutputStream zip, String name, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + xml).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    /**
     * Một dòng; ô "1:43831" là số 43831 mang kiểu 1, ô "s:0" là chữ dùng chung số 0, ô "b:1" là đúng, ô trống thì bỏ
     * qua.
     */
    private static String row(int number, String... cells) {
        return "<row r=\"%d\">%s</row>"
                .formatted(
                        number,
                        String.join(
                                "",
                                IntStream.range(0, cells.length)
                                        .mapToObj(i -> cell("" + (char) ('A' + i) + number, cells[i]))
                                        .toList()));
    }

    private static String cell(String at, String value) {
        if (value.isEmpty()) {
            return "";
        }
        if (value.startsWith("s:")) {
            return "<c r=\"%s\" t=\"s\"><v>%s</v></c>".formatted(at, value.substring(2));
        }
        if (value.startsWith("b:")) {
            return "<c r=\"%s\" t=\"b\"><v>%s</v></c>".formatted(at, value.substring(2));
        }
        if (value.matches("\\d:.*")) {
            return "<c r=\"%s\" s=\"%s\"><v>%s</v></c>".formatted(at, value.charAt(0), value.substring(2));
        }
        return "<c r=\"%s\" t=\"inlineStr\"><is><t>%s</t></is></c>".formatted(at, value);
    }

    private List<String> read(String... sheets) throws IOException {
        Path csv = directory.resolve("ra.csv");
        ExcelFile.toCsv(book(sheets), csv);
        return Files.readAllLines(csv);
    }

    @Test
    @DisplayName(
            "ING-1: file Excel thành CSV: ngày viết theo ISO, tiền lấy số thật, chữ có dấu phẩy nằm trong ngoặc kép")
    void convertsCells() throws IOException {
        assertThat(read(
                        "Nhân viên",
                        row(1, "tên", "sinh", "lương", "vào", "chính thức")
                                + row(2, "s:0", "1:33101", "2:15000000", "3:46000.5", "b:1")
                                + row(3, "Bình", "", "0:0.25", "1:46000", "b:0")))
                .containsExactly(
                        "tên,sinh,lương,vào,chính thức",
                        "\"Nguyễn \"\"Út\"\", con\",1990-08-16,15000000,2025-12-09 12:00:00,true",
                        "Bình,,0.25,2025-12-09,false");
    }

    @Test
    @DisplayName("ING-1: bỏ dòng tiêu đề lớn, dòng trống và cột trống quanh bảng")
    void findsTheTable() throws IOException {
        assertThat(read(
                        "Trang 1",
                        row(1, "", "DANH SÁCH NHÂN VIÊN")
                                + row(3, "", "mã", "", "tên", "tuổi")
                                + row(4, "", "A1", "", "An", "0:30")
                                + row(6, "", "A2", "", "Bình")))
                .containsExactly("mã,tên,tuổi", "A1,An,30", "A2,Bình,");
    }

    @Test
    @DisplayName("ING-1: lấy trang đầu tiên có dữ liệu, kể tên các trang bị bỏ qua, không kể trang ẩn và trang trống")
    void takesTheFirstSheet() throws IOException {
        Path csv = directory.resolve("ra.csv");
        String table = row(1, "mã") + row(2, "A1");
        assertThat(ExcelFile.toCsv(book(".Ẩn", table, "Trống", "", "Khách", table, "Đơn", table), csv))
                .isEqualTo(new Taken("Khách", List.of("Đơn")));
        assertThatThrownBy(() -> ExcelFile.toCsv(book("Trống", ""), csv)).hasMessageContaining("không có dữ liệu");
    }

    @Test
    @DisplayName("ING-14: lấy lần lượt mọi trang có dữ liệu, mỗi trang là một bảng")
    void takesEverySheet() throws IOException {
        Path csv = directory.resolve("ra.csv");
        List<String> seen = new ArrayList<>();
        ExcelFile.eachSheet(
                book(
                        ".Ẩn",
                        row(1, "mã"),
                        "Khách",
                        row(1, "mã") + row(2, "A1"),
                        "Trống",
                        "",
                        "Đơn",
                        row(1, "số") + row(2, "Đ1") + row(3, "Đ2")),
                csv,
                sheet -> seen.add(sheet + " " + Files.readAllLines(csv)));
        assertThat(seen).containsExactly("Khách [mã, A1]", "Đơn [số, Đ1, Đ2]");
    }

    @Test
    @DisplayName("ING-1: ô nằm ngoài bảng ở dòng xa thì dòng đó lệch cột, không mất ô mà không báo")
    void keepsStrayCells() throws IOException {
        String rows = String.join(
                "",
                IntStream.rangeClosed(2, 30).mapToObj(i -> row(i, "A" + i, "x")).toList());
        assertThat(read("Trang 1", row(1, "mã", "tên") + rows + row(31, "A31", "y", "ghi thêm"))
                        .getLast())
                .isEqualTo("A31,y,ghi thêm");
    }

    @Test
    @DisplayName("ING-1: file hỏng hoặc không phải Excel thì nói rõ")
    void refusesBrokenFiles() throws IOException {
        Path csv = directory.resolve("ra.csv");
        Path cut = Files.write(
                directory.resolve("cụt.xlsx"), Arrays.copyOf(Files.readAllBytes(book("A", row(1, "mã"))), 300));
        assertThatThrownBy(() -> ExcelFile.toCsv(cut, csv)).hasMessageContaining("bị hỏng");
        Path other = directory.resolve("khác.docx");
        try (OutputStream out = Files.newOutputStream(other);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            add(zip, "word/document.xml", "<w/>");
        }
        assertThatThrownBy(() -> ExcelFile.toCsv(other, csv))
                .hasMessageContaining("Không đọc được file này như một file Excel");
    }
}
