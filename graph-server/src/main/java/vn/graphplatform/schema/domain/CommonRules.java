package vn.graphplatform.schema.domain;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Luật mà thuộc tính, loại đỉnh, loại cạnh và chỉ mục đều theo: cách đặt tên và thông tin tự đặt. */
final class CommonRules {
    private static final int LONGEST_NAME = 128;
    private static final int LONGEST_USER_DATA = 10_000;
    private static final String NOT_IN_NAMES = "/\\%;,";

    private CommonRules() {}

    /** @param what thứ đang đặt tên, để viết vào câu báo lỗi */
    static String validName(String what, String name) {
        check(name != null && !name.isBlank(), "Chưa đặt tên cho %s", what);
        check(
                name.equals(name.strip()) && name.length() <= LONGEST_NAME,
                "Tên %s dài tối đa 128 ký tự, không có khoảng trắng ở hai đầu",
                what);
        boolean cleanCharacters =
                name.chars().noneMatch(c -> Character.isISOControl(c) || NOT_IN_NAMES.indexOf(c) >= 0);
        check(
                !name.startsWith("~") && cleanCharacters,
                "Tên %s không được bắt đầu bằng ~ và không được chứa / \\ %% ; hay dấu phẩy",
                what);
        return name;
    }

    static Map<String, Object> newUserData(Map<String, Object> wanted) {
        return mergeUserData(Map.of(), wanted, List.of());
    }

    /** Ghép thông tin tự đặt: thêm hoặc thay những mục trong {@code added}, bỏ những mục trong {@code removed}. */
    static Map<String, Object> mergeUserData(
            Map<String, Object> base, Map<String, Object> added, List<String> removed) {
        Map<String, Object> all = new LinkedHashMap<>(base);
        if (added != null) {
            for (Map.Entry<String, Object> entry : added.entrySet()) {
                check(entry.getValue() != null, "Mục '%s' trong thông tin tự đặt chưa có giá trị", entry.getKey());
                all.put(entry.getKey(), entry.getValue());
            }
        }
        removed.forEach(all::remove);
        check(all.toString().length() <= LONGEST_USER_DATA, "Thông tin tự đặt dài quá %d ký tự", LONGEST_USER_DATA);
        return all;
    }
}
