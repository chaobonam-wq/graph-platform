package vn.graphplatform.ingest.relational.domain;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Đổi tên bảng, tên cột thành tên dùng trong đồ thị.
 *
 * <p>Tên luôn lấy nguyên từ nguồn, chỉ bỏ những dấu mà đồ thị không nhận. Không thêm chữ nào và không dịch nghĩa, vì dữ
 * liệu có thể viết bằng bất kỳ ngôn ngữ nào.
 */
public final class GraphNaming {
    /** Chỉ dùng để chọn sẵn cột hiện trên hình. Đoán sai thì hình hiện mã thay cho tên, dữ liệu không đổi gì. */
    private static final Set<String> DISPLAY_WORDS = Set.of("ten", "name", "hoten", "fullname", "title", "tieude");

    private GraphNaming() {}

    /** Bỏ những dấu mà đồ thị không nhận. Tên viết toàn chữ hoa, kiểu Oracle, thì đổi thành chữ thường cho dễ đọc. */
    public static String clean(String name) {
        if (name == null) {
            return "";
        }
        String clean = name.replaceAll("[/\\\\%;,\\s\\p{Cntrl}]+", "_").replaceAll("^[~_]+|_+$", "");
        return clean.equals(clean.toUpperCase(Locale.ROOT)) ? clean.toLowerCase(Locale.ROOT) : clean;
    }

    /** Tên cột có chứa trọn tên này không, không kể dấu và chữ hoa: {@code mã_người_gọi} có chứa {@code Người}. */
    static boolean mentions(String column, String name) {
        List<String> wanted = words(name);
        return !wanted.isEmpty() && Collections.indexOfSubList(words(column), wanted) >= 0;
    }

    /** Tên có từ hai tiếng trở lên. Tên một tiếng như {@code id} thì cột nào cũng có, nên không nói lên điều gì. */
    static boolean isSpecific(String name) {
        return words(name).size() > 1;
    }

    /** Cột này có vẻ là tên gọi của dòng. */
    static boolean isDisplayName(String column) {
        String plain = plain(splitCamelCase(clean(column)));
        return DISPLAY_WORDS.contains(plain.replace("_", ""))
                || Arrays.stream(plain.split("_")).anyMatch(DISPLAY_WORDS::contains);
    }

    /** Các tiếng trong tên. Chữ s số nhiều ở cuối được bỏ, để {@code customer_id} khớp với bảng {@code customers}. */
    private static List<String> words(String text) {
        return Arrays.stream(plain(splitCamelCase(clean(text))).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isEmpty())
                .map(word -> word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word)
                .toList();
    }

    /** {@code departmentId} thành {@code department_Id}. */
    private static String splitCamelCase(String text) {
        return text.replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", "_");
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[đĐ]", "d")
                .toLowerCase(Locale.ROOT);
    }
}
