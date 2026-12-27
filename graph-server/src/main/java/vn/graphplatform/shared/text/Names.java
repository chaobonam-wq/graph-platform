package vn.graphplatform.shared.text;

import static vn.graphplatform.shared.error.DomainException.check;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Kiểm tra và tìm theo tên. */
public final class Names {
    /** Khác nhau quá một phần ba số chữ cái thì coi như hai tên khác hẳn. */
    private static final double CLOSE = 0.34;

    private static final int LONGEST_COMPARED = 100;
    private static final int LONGEST_DISPLAY = 48;

    private Names() {}

    /** Tên dùng trong địa chỉ web: chữ thường không dấu, số, gạch dưới. */
    public static String code(String what, String name) {
        check(
                name != null && name.matches("[a-z][a-z0-9_]{0,47}"),
                "Tên %s phải bắt đầu bằng chữ thường, chỉ gồm chữ thường không dấu, số và gạch dưới, tối đa 48 ký tự",
                what);
        return name;
    }

    /** Tên để hiển thị. Bỏ trống thì dùng {@code fallback}. */
    public static String display(String text, String fallback) {
        String name = text == null || text.isBlank() ? fallback : text.strip();
        check(name.length() <= LONGEST_DISPLAY, "Tên hiển thị dài tối đa %d ký tự", LONGEST_DISPLAY);
        return name;
    }

    /** Tên đã có người dùng thì thêm số: {@code Nhân sự (2)}. Tên dài thì cắt bớt để vẫn đủ chỗ cho số. */
    public static String numbered(String display, int number) {
        String suffix = " (" + number + ")";
        return display.substring(0, Math.min(display.length(), LONGEST_DISPLAY - suffix.length())) + suffix;
    }

    /** Mô tả tự do, để trống cũng được. */
    public static String note(String text) {
        String note = text == null ? "" : text.strip();
        check(note.length() <= 500, "Mô tả dài tối đa 500 ký tự");
        return note;
    }

    /**
     * Những mục có tên chứa {@code query}, không phân biệt hoa thường. Gõ không dấu thì tìm bất kể dấu, "ha noi" ra cả
     * "Hà Nội"; gõ có dấu thì tìm đúng dấu đó. Bỏ trống {@code query} thì giữ hết.
     */
    public static <T> List<T> search(List<T> items, String query, Function<T, String> name) {
        if (query == null || query.isBlank()) {
            return items;
        }
        String wanted = tidy(query.strip());
        boolean anyMark = !plain(wanted).equals(wanted);
        return items.stream()
                .filter(item -> {
                    String text = tidy(name.apply(item));
                    return (anyMark ? text : plain(text)).contains(wanted);
                })
                .toList();
    }

    /**
     * Tra ngược: chữ trong dữ liệu là những tên nào trong số tên người dùng đã gõ. Cùng quy tắc với {@link #search},
     * nhưng phải khớp trọn tên.
     *
     * @return nhận chữ trong dữ liệu, trả về các tên khớp, viết như lúc gõ
     */
    public static Function<String, List<String>> matcher(Collection<String> typed) {
        Map<String, List<String>> exact = typed.stream().collect(Collectors.groupingBy(Names::tidy));
        Map<String, List<String>> bare = typed.stream()
                .filter(name -> bare(name).equals(tidy(name)))
                .collect(Collectors.groupingBy(Names::bare));
        return actual -> {
            String name = tidy(actual.strip());
            return Stream.concat(
                            exact.getOrDefault(name, List.of()).stream(),
                            bare.isEmpty() ? Stream.empty() : bare.getOrDefault(plain(name), List.of()).stream())
                    .distinct()
                    .toList();
        };
    }

    /** Chữ thường đã bỏ dấu: "Đồ thị" thành "do thi". */
    public static String bare(String text) {
        return plain(tidy(text));
    }

    /**
     * Lời gợi ý khi gõ tên không có: ". Tên gần giống: 'họ_tên'", hoặc rỗng nếu chẳng có tên nào giống. Gần giống là
     * khác dấu, khác hoa thường, thừa thiếu vài chữ cái, hoặc tên này nằm trong tên kia.
     */
    public static String hint(String wanted, Collection<String> names) {
        String word = loose(wanted);
        List<String> close = names.stream()
                .filter(name -> distance(word, loose(name)) <= CLOSE)
                .sorted(Comparator.comparingDouble(name -> distance(word, loose(name))))
                .limit(3)
                .toList();
        return close.isEmpty() ? "" : ". Tên gần giống: '" + String.join("', '", close) + "'";
    }

    private static String loose(String name) {
        return bare(name).replaceAll("[\\s_-]+", "_");
    }

    /** Từ 0 là như nhau tới 1 là khác hẳn. */
    private static double distance(String a, String b) {
        int longest = Math.max(a.length(), b.length());
        if (Math.min(a.length(), b.length()) >= 3 && (a.contains(b) || b.contains(a))) {
            return CLOSE * (longest - Math.min(a.length(), b.length())) / longest;
        }
        if (longest > LONGEST_COMPARED) {
            return 1;
        }
        // Khoảng cách Levenshtein: ít nhất phải thêm, bớt, đổi mấy chữ cái để chữ này thành chữ kia.
        int[] row = IntStream.rangeClosed(0, b.length()).toArray();
        for (int i = 1; i <= a.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int changed = corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                corner = row[j];
                row[j] = Math.min(changed, 1 + Math.min(row[j], row[j - 1]));
            }
        }
        return longest == 0 ? 0 : (double) row[b.length()] / longest;
    }

    /** Một chữ có dấu có thể viết bằng hai cách trong máy, nên đưa về cùng một cách trước khi so. */
    private static String tidy(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd');
    }
}
