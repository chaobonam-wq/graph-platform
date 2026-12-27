package vn.graphplatform.ingest.relational.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.graphplatform.ingest.connector.DatabaseTable.Evidence;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/** Những gì biết được về một cột của file sau khi xem các giá trị của nó. */
final class ColumnProfile {
    private static final Pattern WHOLE = Pattern.compile("-?(0|[1-9]\\d{0,17})");
    private static final Pattern POINT = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?");
    /** Kiểu viết số của Việt Nam: 1.234.567,8. */
    private static final Pattern COMMA = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|0|[1-9]\\d*)(,\\d+)?");

    private static final Pattern FLAG = Pattern.compile("(?i)true|false");
    /** Chữ dài hơn thế này thì không phải mã, khỏi nhớ. */
    private static final int LONGEST_KEY = 100;
    /** Trùng quá một phần ngần này thì không còn là cột phân biệt các dòng, dù dữ liệu có vài dòng bị lặp. */
    private static final int REPEATED = 10;

    private static final int SURE_AFTER = 100;
    private static final int MOST_SHAPES = 20;

    /** Các kiểu viết ngày nhận ra được. */
    enum DateStyle {
        ISO(null, "(?<y>\\d{4})-(?<m>\\d{2})-(?<d>\\d{2})([ T]\\d{2}:\\d{2}(:\\d{2})?)?"),
        SLASH("d/M/yyyy[ H:mm[:ss]]", "(?<d>\\d{1,2})/(?<m>\\d{1,2})/(?<y>\\d{4})( \\d{1,2}:\\d{2}(:\\d{2})?)?"),
        DASH("d-M-yyyy[ H:mm[:ss]]", "(?<d>\\d{1,2})-(?<m>\\d{1,2})-(?<y>\\d{4})( \\d{1,2}:\\d{2}(:\\d{2})?)?");

        /** Viết như trong ánh xạ nhập, null là kiểu mặc định. */
        final String format;

        private final Pattern pattern;

        DateStyle(String format, String pattern) {
            this.format = format;
            this.pattern = Pattern.compile(pattern);
        }

        private boolean fits(String text) {
            Matcher found = pattern.matcher(text);
            return found.matches() && within(found.group("d"), 31) && within(found.group("m"), 12);
        }

        private static boolean within(String part, int most) {
            int value = Integer.parseInt(part);
            return value >= 1 && value <= most;
        }
    }

    final String name;
    private long filled;
    private long repeated;
    private boolean whole = true;
    private boolean point = true;
    private boolean comma = true;
    private boolean flag = true;
    private boolean onlyComma;
    private boolean onlyPoint;
    private boolean fraction;
    /** Bao nhiêu giá trị viết đúng từng kiểu, để biết cột chỉ có vài ô viết sai hay vốn là thứ khác. */
    private long wholes;

    private long points;
    private long commas;
    private long flags;
    private final Map<DateStyle, Long> dated = new EnumMap<>(DateStyle.class);
    private final Set<DateStyle> dates = EnumSet.allOf(DateStyle.class);
    /** Các giá trị khác nhau, null khi đã rõ cột này lặp nhiều. */
    private Set<String> distinct = new HashSet<>();
    /** Vài giá trị để đem so với khóa của file khác. */
    private final Set<String> samples = new HashSet<>();

    private final Set<String> shapes = new HashSet<>();

    ColumnProfile(String name) {
        this.name = name;
    }

    void see(String value) {
        if (value.isEmpty()) {
            return;
        }
        filled++;
        boolean asPoint = POINT.matcher(value).matches();
        boolean asComma = COMMA.matcher(value).matches();
        boolean asWhole = WHOLE.matcher(value).matches();
        boolean asFlag = FLAG.matcher(value).matches();
        if (asWhole) {
            wholes++;
        }
        if (asPoint) {
            points++;
        }
        if (asComma) {
            commas++;
        }
        if (asFlag) {
            flags++;
        }
        whole = whole && asWhole;
        point = point && asPoint;
        comma = comma && asComma;
        onlyPoint |= asPoint && !asComma;
        onlyComma |= asComma && !asPoint;
        fraction |= value.indexOf(',') >= 0;
        flag = flag && asFlag;
        for (DateStyle style : DateStyle.values()) {
            if (style.fits(value)) {
                dated.merge(style, 1L, Long::sum);
            } else {
                dates.remove(style);
            }
        }
        if (samples.size() < 2_000) {
            samples.add(value.length() > LONGEST_KEY ? "" : value);
        }
        if (shapes.size() < MOST_SHAPES) {
            shapes.add(shape(value));
        }
        if (distinct == null) {
            return;
        }
        if (value.length() > LONGEST_KEY) {
            distinct = null;
        } else if (!distinct.add(value) && ++repeated * REPEATED > filled && filled > SURE_AFTER) {
            distinct = null;
        }
    }

    /** Chữ giữ nguyên, dãy số chỉ còn là "có số ở đây": NG000123 và NG99 cùng một dáng. */
    private static String shape(String value) {
        return value.length() > LONGEST_KEY ? "" : value.replaceAll("\\d+", "9");
    }

    /** Mọi giá trị đều là số, và có số chỉ viết được theo kiểu Việt Nam, như 1.234.567 hay 12,5. */
    boolean writesComma() {
        return filled > 0 && comma && onlyComma;
    }

    boolean writesPoint() {
        return filled > 0 && point && onlyPoint;
    }

    /** Kiểu viết ngày của cột, null nếu cột không chứa ngày. */
    DateStyle dateStyle() {
        return filled == 0 || dates.isEmpty() ? null : dates.iterator().next();
    }

    /** Như trên, nhưng cho phép tới nửa số ô viết sai. */
    DateStyle nearDateStyle() {
        return dated.entrySet().stream()
                .filter(style -> most(style.getValue()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    private boolean most(long fitting) {
        return fitting * 2 >= filled;
    }

    /**
     * Những kiểu hợp với ít nhất nửa số giá trị; cột trống thì kiểu nào cũng hợp. Dùng khi đồ thị đã biết cột này: lần
     * trước "tuổi" là số thì lần này một ô ghi "hai mươi" là ô viết sai, chứ không phải lý do để thêm một thuộc tính
     * "tuổi" thứ hai bằng chữ.
     */
    Set<DataType> nearly(boolean decimalComma, DateStyle dateStyle) {
        Set<DataType> found = EnumSet.noneOf(DataType.class);
        if (most(wholes)) {
            found.add(DataType.LONG);
        }
        if (most(decimalComma ? commas : points)) {
            found.add(DataType.DOUBLE);
        }
        if (most(flags)) {
            found.add(DataType.BOOLEAN);
        }
        if (filled == 0 || dateStyle != null && most(dated.getOrDefault(dateStyle, 0L))) {
            found.add(DataType.DATE);
        }
        return found;
    }

    DataType type(boolean decimalComma, DateStyle dateStyle) {
        if (filled == 0) {
            return DataType.TEXT;
        }
        if (whole) {
            return DataType.LONG;
        }
        if (decimalComma ? comma : point) {
            return decimalComma && !fraction ? DataType.LONG : DataType.DOUBLE;
        }
        if (flag) {
            return DataType.BOOLEAN;
        }
        return dates.contains(dateStyle) ? DataType.DATE : DataType.TEXT;
    }

    /** Chữ hoặc số nguyên. Ngày giờ và số lẻ không lặp lại chỉ là tình cờ. */
    boolean canBeKey() {
        DataType type = type(false, dateStyle());
        return type == DataType.TEXT || type == DataType.LONG;
    }

    /** Có trống thật, chứ không phải một hai ô bị sót trong một file dài. */
    boolean optional(long rows) {
        return (rows - filled) * 100 > rows;
    }

    /** Dòng nào cũng có giá trị, và không giá trị nào lặp lại. */
    boolean unique(long rows) {
        return rows > 0 && filled == rows && distinct != null && repeated == 0;
    }

    /** Như trên nhưng bỏ qua vài dòng bị lặp trong một file dài. */
    boolean nearlyUnique(long rows) {
        return rows > SURE_AFTER && filled == rows && distinct != null && repeated * 50 <= filled;
    }

    int size() {
        return distinct == null ? 0 : distinct.size();
    }

    /**
     * Các giá trị viết theo cùng vài dáng, như NG01, NG02 hay 1, 2, 3. Mã thì như vậy, còn họ tên thì mỗi người một
     * dáng, nên họ tên không trùng trong một file ngắn chỉ là tình cờ.
     */
    boolean uniform() {
        return shapes.size() == 1 || shapes.size() < MOST_SHAPES && shapes.size() * 2L <= filled;
    }

    /**
     * Mã có chữ hoặc có số 0 đứng đầu, như NG0012 hay 0987. Trùng được những mã ấy thì không phải tình cờ, còn các số
     * 1, 2, 3 thì có.
     */
    boolean coded() {
        return filled > 0 && !whole;
    }

    /**
     * So các giá trị của cột này với khóa của bảng khác. Đủ khớp thì trả về số liệu, để người dùng tự quyết có nối hai
     * bảng hay không. Dữ liệu thật hay có vài dòng trỏ vào chỗ không có, nên chỉ đòi chín phần mười.
     *
     * @param complete đã xem hết file kia. Chưa hết thì không tìm thấy chưa nói lên điều gì, đành so dáng của mã
     */
    Optional<Evidence> matches(ColumnProfile key, boolean complete) {
        if (filled == 0 || key.distinct == null) {
            return Optional.empty();
        }
        long matched = samples.stream().filter(key.distinct::contains).count();
        long checked = samples.size();
        boolean enough = complete
                ? matched * 10 >= checked * 9
                : matched > 0 && key.shapes.size() < MOST_SHAPES && key.shapes.containsAll(shapes);
        return enough ? Optional.of(new Evidence(matched, checked, !complete)) : Optional.empty();
    }
}
