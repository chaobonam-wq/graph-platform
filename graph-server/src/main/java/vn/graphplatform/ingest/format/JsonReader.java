package vn.graphplatform.ingest.format;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MappingIterator;
import tools.jackson.databind.json.JsonMapper;

/**
 * Đọc file JSON: một danh sách các đối tượng, hoặc mỗi dòng một đối tượng. Đối tượng nằm trong đối tượng thì thành các
 * cột có dấu chấm, ví dụ {@code địa_chỉ.tỉnh}. Chỗ đang đọc là số đối tượng đã qua.
 */
final class JsonReader implements RowReader {
    /** Số có phần lẻ được giữ đúng từng chữ số. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private final TextInput in;
    private final long to;
    /** Null nếu file viết kiểu mỗi dòng một đối tượng. */
    private final MappingIterator<Object> list;

    private long count;

    JsonReader(TextInput in, long from, long to) {
        this.in = in;
        this.to = to;
        while (Character.isWhitespace(in.peek())) {
            in.next();
        }
        list = in.peek() == '[' ? JSON.readerFor(Object.class).readValues(in.rest()) : null;
        while (count < from && read() != null) {
            count++;
        }
    }

    @Override
    public List<String> columns() {
        return null;
    }

    @Override
    public SourceRow next() {
        SourceRow sourceRow = count >= to ? null : read();
        if (sourceRow != null) {
            count++;
        }
        return sourceRow;
    }

    private SourceRow read() {
        if (list != null) {
            try {
                return list.hasNextValue() ? row("" + (count + 1), list.nextValue()) : null;
            } catch (JacksonException e) {
                throw bad("File JSON hỏng ở phần tử thứ %d: %s", count + 1, e.getOriginalMessage());
            }
        }
        long line = in.line();
        String text = in.nextLine();
        while (text != null && text.isBlank()) {
            line = in.line();
            text = in.nextLine();
        }
        return text == null ? null : parse("" + line, text);
    }

    static SourceRow parse(String place, String text) {
        try {
            return row(place, JSON.readValue(text, Object.class));
        } catch (JacksonException e) {
            return SourceRow.broken(
                    place, text, "Không phải một đối tượng JSON viết trọn trong một dòng: " + e.getOriginalMessage());
        }
    }

    private static SourceRow row(String place, Object content) {
        if (!(content instanceof Map<?, ?> object)) {
            return SourceRow.broken(place, "" + content, "Không phải một đối tượng JSON");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        flatten("", object, values);
        return SourceRow.of(place, values);
    }

    private static void flatten(String prefix, Map<?, ?> object, Map<String, Object> out) {
        object.forEach((key, value) -> {
            if (value instanceof Map<?, ?> inner) {
                flatten(prefix + key + ".", inner, out);
            } else {
                out.put(prefix + key, value);
            }
        });
    }

    @Override
    public String position() {
        return "" + count;
    }

    @Override
    public int percent() {
        return in.percent();
    }

    @Override
    public void close() {
        in.close();
    }
}
