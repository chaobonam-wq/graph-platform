package vn.graphplatform.ingest.format;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.schema.model.Values;

/**
 * Một dòng đọc được từ nguồn.
 *
 * @param place dòng này nằm ở đâu, viết cho người đọc; đọc lại nguồn thì vẫn ra đúng chỗ đó
 * @param values tên cột → giá trị
 * @param problem vì sao không đọc được dòng này, null là đọc được
 */
public record SourceRow(String place, Map<String, Object> values, String problem) {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    /** Tên cột giữ nguyên nội dung của một dòng không tách ra được. */
    public static final String RAW = "~nội dung";

    public static SourceRow of(String place, Map<String, Object> values) {
        return new SourceRow(place, values, null);
    }

    public static SourceRow broken(String place, String raw, String problem) {
        return new SourceRow(place, Map.of(RAW, raw.length() <= 1000 ? raw : raw.substring(0, 1000) + "…"), problem);
    }

    /** Dạng chữ của một ô. */
    public static String text(Object value) {
        return switch (value) {
            case String text -> text;
            case BigDecimal number -> number.toPlainString();
            case Double number -> BigDecimal.valueOf(number).toPlainString();
            case List<?> list -> JSON.writeValueAsString(list);
            case Map<?, ?> map -> JSON.writeValueAsString(map);
            default -> String.valueOf(Values.show(value));
        };
    }
}
