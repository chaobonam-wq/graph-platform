package vn.graphplatform.ingest.format;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.graphplatform.ingest.format.Format.Kind;
import vn.graphplatform.shared.error.DomainException;

class FormatTest {
    private static final Format CSV = new Format(Kind.CSV, null, null, true, true, null);
    private static final Format JSON = new Format(Kind.JSON, null, null, false, false, null);

    private static List<SourceRow> read(Format format, String text) {
        return read(format, text.getBytes(Format.charset(format.charset())), 0, Long.MAX_VALUE);
    }

    private static List<SourceRow> read(Format format, byte[] content, long from, long to) {
        List<SourceRow> rows = new ArrayList<>();
        try (RowReader reader = format.read(new ByteArrayInputStream(content), content.length, from, to)) {
            for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
                rows.add(sourceRow);
            }
        }
        return rows;
    }

    private static void refused(String message, Format format, String text) {
        assertThatThrownBy(() -> read(format, text))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(message);
    }

    @Test
    @DisplayName(
            "ING-2: CSV có ngoặc kép, dấu phẩy và xuống dòng trong ô, dòng trống, BOM, kiểu xuống dòng nào cũng được")
    void csv() {
        List<SourceRow> rows = read(CSV, "\uFEFFtên, ghi chú ,\r\nAn,\"a, \"\"b\"\"\nc\",1\r\n\r\nBình,,2\rChi,x,3");
        assertThat(rows)
                .containsExactly(
                        SourceRow.of("2", Map.of("tên", "An", "ghi chú", "a, \"b\"\nc", "cột 3", "1")),
                        SourceRow.of("5", Map.of("tên", "Bình", "ghi chú", "", "cột 3", "2")),
                        SourceRow.of("5", Map.of("tên", "Chi", "ghi chú", "x", "cột 3", "3")));
        SourceRow broken = read(CSV, "a,b\n1\n1,2,3\n1,2").getFirst();
        assertThat(broken.problem()).isEqualTo("Dòng có 1 ô, cần 2 ô");
        assertThat(broken.values()).isEqualTo(Map.of("a", "1"));
        refused("Dòng 2 có dấu ngoặc kép mở ra", CSV, "a,b\n\"1,2\n3,4\n");
        refused("hai cột cùng tên 'a'", CSV, "a,b,a\n1,2,3");
        refused("không có dòng nào", CSV, "\n\n");
    }

    @Test
    @DisplayName("ING-2: file chữ với dấu ngăn tùy chọn, không có dòng tên cột")
    void text() {
        Format bars = new Format(Kind.CSV, null, "||", false, false, List.of("a", "b"));
        assertThat(read(bars, "1||\"x\n2||y|z"))
                .extracting(SourceRow::values)
                .containsExactly(Map.of("a", "1", "b", "\"x"), Map.of("a", "2", "b", "y|z"));
        Format tabs = new Format(Kind.CSV, null, "\t", true, false, null);
        assertThat(read(tabs, "1\t2\n"))
                .extracting(SourceRow::values)
                .containsExactly(Map.of("cột 1", "1", "cột 2", "2"));
        assertThat(read(tabs, "")).isEmpty();
    }

    @Test
    @DisplayName("ING-2: JSON dạng danh sách hoặc mỗi dòng một đối tượng; đối tượng lồng nhau thành cột có dấu chấm")
    void json() {
        List<SourceRow> lines = read(
                JSON,
                "{\"tên\":\"An\",\"ở\":{\"tỉnh\":\"Huế\",\"số\":1.10}}\n\n{hỏng\n[1]\n{\"thẻ\":[\"a\",\"b\"],\"x\":null}\n");
        assertThat(lines).extracting(SourceRow::place).containsExactly("1", "3", "4", "5");
        assertThat(lines.getFirst().values())
                .isEqualTo(Map.of("tên", "An", "ở.tỉnh", "Huế", "ở.số", new BigDecimal("1.10")));
        assertThat(lines.get(1).problem()).contains("Không phải một đối tượng JSON");
        assertThat(lines.get(1).values()).isEqualTo(Map.of(SourceRow.RAW, "{hỏng"));
        assertThat(lines.get(2).problem()).contains("Không phải một đối tượng JSON");
        assertThat(lines.get(3).values())
                .containsEntry("thẻ", List.of("a", "b"))
                .containsEntry("x", null);

        assertThat(read(JSON, " [ {\"a\":1},\n 5, {\"a\":2} ]"))
                .extracting(sourceRow -> sourceRow.values().get("a"))
                .containsExactly(1, null, 2);
        refused("hỏng ở phần tử thứ 2", JSON, "[{\"a\":1}, {\"a\" 2}]");
    }

    @Test
    @DisplayName("ING-2: đọc được bảng mã khác và file nén; sai bảng mã thì báo lỗi chứ không thay chữ")
    void encodings() throws IOException {
        Format old = new Format(Kind.CSV, "windows-1258", null, true, true, null);
        assertThat(read(old, "a\nđâu"))
                .extracting(sourceRow -> sourceRow.values().get("a"))
                .containsExactly("đâu");
        Format utf16 = new Format(Kind.CSV, "UTF-16LE", null, true, true, null);
        assertThat(read(utf16, "\uFEFFtên\nHuế"))
                .extracting(sourceRow -> sourceRow.values().get("tên"))
                .containsExactly("Huế");
        assertThatThrownBy(() -> read(CSV, "a\nđâu".getBytes(Charset.forName("windows-1258")), 0, 10))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("không đọc được bằng bảng mã UTF-8");
        assertThatThrownBy(() -> new Format(Kind.CSV, "la-lam", null, true, true, null).validate())
                .hasMessageContaining("la-lam");

        ByteArrayOutputStream zipped = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(zipped)) {
            out.write("a\n1\n2\n".getBytes(StandardCharsets.UTF_8));
        }
        assertThat(read(CSV, zipped.toByteArray(), 0, 10))
                .extracting(sourceRow -> sourceRow.values().get("a"))
                .containsExactly("1", "2");
    }

    @Test
    @DisplayName("ING-4: mở lại file ở chỗ đang đọc dở thì được đúng những dòng còn lại")
    void positions() {
        for (Format format : List.of(CSV, JSON)) {
            StringBuilder text = new StringBuilder(format == CSV ? "a,b\n" : "");
            for (int i = 0; i < 20_000; i++) {
                text.append(format == CSV ? i + ",\"x\ny\"\n" : "{\"a\":\"" + i + "\"}\n");
            }
            byte[] content = text.toString().getBytes(StandardCharsets.UTF_8);
            String position;
            try (RowReader reader = format.read(new ByteArrayInputStream(content), content.length, 0, Long.MAX_VALUE)) {
                assertThat(reader.position()).isEqualTo("0");
                for (int i = 0; i < 12_345; i++) {
                    reader.next();
                }
                position = reader.position();
                assertThat(reader.percent()).isBetween(50, 99);
            }
            List<SourceRow> rest = read(format, content, Format.rows(position, 0), 12_350);
            assertThat(rest)
                    .extracting(sourceRow -> sourceRow.values().get("a"))
                    .containsExactly("12345", "12346", "12347", "12348", "12349");
            assertThat(rest.getFirst().place()).isEqualTo(format == CSV ? "" + (12_345 * 2 + 2) : "12346");
        }
    }

    @Test
    @DisplayName("ING-2: tin Kafka viết kiểu CSV hoặc JSON")
    void messages() {
        Format csv = new Format(Kind.CSV, null, ";", true, true, List.of("a", "b"));
        assertThat(csv.parse("0:1", "1;\"x;y\"".getBytes()))
                .isEqualTo(SourceRow.of("0:1", Map.of("a", "1", "b", "x;y")));
        assertThat(csv.parse("0:2", "1".getBytes()).problem()).contains("cần 2 ô");
        assertThat(csv.parse("0:3", new byte[0]).problem()).isEqualTo("Tin trống");
        assertThat(csv.parse("0:4", "\"1".getBytes()).problem()).contains("ngoặc kép");
        assertThat(JSON.parse("0:5", "{\"a\":\n{\"b\":true}}".getBytes()))
                .isEqualTo(SourceRow.of("0:5", Map.of("a.b", true)));
    }
}
