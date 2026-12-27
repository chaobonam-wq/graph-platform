package vn.graphplatform.ingest.format;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import vn.graphplatform.shared.error.DomainException;

/**
 * Cách viết dữ liệu trong một file hoặc trong một tin Kafka.
 *
 * @param delimiter dấu ngăn cột của CSV, có thể dài hơn một chữ
 * @param quotes ô của CSV có thể nằm trong ngoặc kép
 * @param header dòng đầu của CSV là tên cột
 * @param columns tên cột khi CSV không có dòng tên cột; để trống thì là "cột 1", "cột 2"…
 */
public record Format(
        Kind kind, String charset, String delimiter, boolean quotes, boolean header, List<String> columns) {
    /** Dạng của file. */
    public enum Kind {
        CSV,
        JSON
    }

    /** CSV do chính máy chủ ghi ra. */
    public static final Format OWN_CSV = new Format(Kind.CSV, null, ",", true, true, null);

    public Format {
        charset = charset == null || charset.isBlank() ? StandardCharsets.UTF_8.name() : charset.strip();
        delimiter = delimiter == null || delimiter.isEmpty() ? "," : delimiter;
        columns = columns == null
                ? List.of()
                : columns.stream().map(String::strip).toList();
    }

    public void validate() {
        check(kind != null, "Chưa chọn định dạng CSV hay JSON");
        charset(charset);
        check(
                delimiter.length() <= 10 && delimiter.chars().noneMatch(c -> c == '\n' || c == '\r' || c == '"'),
                "Dấu ngăn cột không hợp lệ");
        check(columns.stream().noneMatch(String::isEmpty), "Có tên cột bị trống");
        check(new HashSet<>(columns).size() == columns.size(), "Có hai cột cùng tên");
    }

    /**
     * Đọc các dòng từ sau dòng thứ {@code from} tới hết dòng thứ {@code to}.
     *
     * @param size kích thước file, để biết đã đọc được bao nhiêu phần
     */
    public RowReader read(InputStream in, long size, long from, long to) {
        TextInput text = new TextInput(in, size, charset(charset));
        try {
            return kind == Kind.CSV ? new CsvReader(text, this, from, to) : new JsonReader(text, from, to);
        } catch (RuntimeException e) {
            text.close();
            throw e;
        }
    }

    /** Đọc một tin chỉ gồm một dòng. */
    public SourceRow parse(String place, byte[] content) {
        if (kind == Kind.JSON) {
            return JsonReader.parse(place, new String(content, charset(charset)));
        }
        Format plain = new Format(kind, charset, delimiter, quotes, false, columns);
        try (RowReader reader = plain.read(new ByteArrayInputStream(content), content.length, 0, 1)) {
            SourceRow sourceRow = reader.next();
            return sourceRow == null
                    ? SourceRow.broken(place, "", "Tin trống")
                    : new SourceRow(place, sourceRow.values(), sourceRow.problem());
        } catch (DomainException e) {
            return SourceRow.broken(place, new String(content, charset(charset)), e.getMessage());
        }
    }

    /** Chữ thì không có byte 0, trừ khi viết bằng UTF-16. PDF là ngoại lệ: phần đầu của nó có khi toàn chữ. */
    public static boolean isText(byte[] start) {
        String charset = charset(start);
        if (charset.startsWith("UTF-16") || gzip(start)) {
            return true;
        }
        boolean pdf = new String(start, 0, Math.min(5, start.length), StandardCharsets.US_ASCII).equals("%PDF-");
        return !pdf && IntStream.range(0, start.length).allMatch(i -> start[i] != 0);
    }

    private static boolean gzip(byte[] start) {
        return start.length > 1 && start[0] == 0x1f && (start[1] & 0xff) == 0x8b;
    }

    /** Đoán cách viết của một file từ tên và phần đầu của nó. Người dùng xem thử rồi sửa lại được. */
    public static Format guess(String name, byte[] start) {
        boolean json = name.toLowerCase(Locale.ROOT).matches(".*\\.(json|jsonl|ndjson)(\\.gz)?");
        String charset = charset(start);
        if (json) {
            return new Format(Kind.JSON, charset, null, false, false, null);
        }
        String first = "";
        try (TextInput in = new TextInput(new ByteArrayInputStream(start), start.length, charset(charset))) {
            first = Objects.requireNonNullElse(in.nextLine(), "");
        } catch (DomainException e) {
            // Không đọc nổi dòng đầu thì cứ coi là dấu phẩy, lúc xem thử người dùng sẽ thấy lỗi.
        }
        String line = first;
        String delimiter = Stream.of(",", ";", "\t", "|")
                .max(Comparator.comparingInt(mark -> line.split(Pattern.quote(mark), -1).length))
                .orElseThrow();
        return new Format(Kind.CSV, charset, delimiter, true, true, null);
    }

    private static String charset(byte[] start) {
        if (start.length > 1 && (start[0] & 0xff) == 0xff && (start[1] & 0xff) == 0xfe) {
            return "UTF-16LE";
        }
        if (start.length > 1 && (start[0] & 0xff) == 0xfe && (start[1] & 0xff) == 0xff) {
            return "UTF-16BE";
        }
        if (gzip(start)) {
            return StandardCharsets.UTF_8.name();
        }
        // Phần đầu có thể bị cắt giữa một chữ, nên chỉ tính là sai khi lỗi nằm trước ba byte cuối.
        ByteBuffer bytes = ByteBuffer.wrap(start);
        boolean wrong = StandardCharsets.UTF_8
                        .newDecoder()
                        .decode(bytes, CharBuffer.allocate(start.length), true)
                        .isError()
                && bytes.remaining() > 3;
        return wrong ? "windows-1258" : StandardCharsets.UTF_8.name();
    }

    public static Charset charset(String name) {
        try {
            return Charset.forName(name);
        } catch (IllegalArgumentException e) {
            throw bad("Không có bảng mã tên '%s'", name);
        }
    }

    /** Số dòng đã qua, viết trong chỗ đánh dấu. */
    public static long rows(String position, long otherwise) {
        return position == null ? otherwise : Long.parseLong(position);
    }
}
