package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Hình thức của một loại khi vẽ lên màn hình: màu, cỡ, chữ hiện kèm. Không khai báo thì lấy những giá trị ở đây. */
final class LabelStyles {
    private static final int LONGEST = 4000;
    /**
     * Màu cho loại chưa chọn màu, lấy lần lượt. Cùng bảng với giao diện (palette.ts), người mù màu vẫn phân biệt được.
     */
    private static final List<String> COLORS = List.of(
            "#0a9aa6", "#ee7d1b", "#7857d6", "#0b7f3f", "#f0567a", "#2f74e0", "#c98a00", "#c04ea6", "#5aa82e",
            "#b3372f");

    private LabelStyles() {}

    /** @param primaryKeys có khóa chính thì hiện khóa chính, vì đọc dễ hơn ID */
    static Map<String, Object> ofVertex(long labelId, List<String> primaryKeys, Map<String, Object> wanted) {
        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put("icon", "");
        defaults.put("color", colorOf(labelId));
        defaults.put("size", "NORMAL");
        defaults.put("display_fields", primaryKeys.isEmpty() ? List.of("~id") : List.copyOf(primaryKeys));
        defaults.put("join_symbols", List.of("-"));
        return merge(defaults, wanted);
    }

    static Map<String, Object> ofEdge(long labelId, Map<String, Object> wanted) {
        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put("color", colorOf(labelId));
        defaults.put("with_arrow", true);
        defaults.put("line_type", "SOLID");
        defaults.put("thickness", "NORMAL");
        defaults.put("display_fields", List.of("~id"));
        defaults.put("join_symbols", List.of("-"));
        return merge(defaults, wanted);
    }

    /** Mục nào trong {@code wanted} là null thì giữ nguyên như {@code base}. */
    static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> wanted) {
        Map<String, Object> style = new LinkedHashMap<>(base);
        if (wanted != null) {
            for (Map.Entry<String, Object> entry : wanted.entrySet()) {
                if (entry.getValue() != null) {
                    style.put(entry.getKey(), entry.getValue());
                }
            }
        }
        check(style.toString().length() <= LONGEST, "Phần hình thức quá dài");
        return style;
    }

    private static String colorOf(long labelId) {
        return COLORS.get((int) ((labelId - 1) % COLORS.size()));
    }
}
