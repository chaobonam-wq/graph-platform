package vn.graphplatform.ai.answer.domain;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/**
 * Viết kết quả đọc từ đồ thị thành chữ cho mô hình đọc: ngắn hơn JSON nhiều lần, và gọi đỉnh bằng tên chứ không bằng
 * ID.
 */
public final class GraphText {
    private static final int LONGEST_VALUE = 300;
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final String MORE = "(còn nữa nhưng không ghi hết)";

    /** Số từ mức này trở lên thì tách từng nhóm ba chữ số, nếu không mô hình nhỏ chép lại hay sai một số không. */
    private static final long LONG_NUMBER = 10_000;

    /** Ngày giờ theo dạng gửi cho giao diện, "2026-08-19 16:37:23.000". */
    private static final Pattern DATE = Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2}) (\\d{2}:\\d{2}):\\d{2}\\.\\d{3}$");

    private static final String MIDNIGHT = " 00:00";

    private final Schema schema;
    private final int rows;
    private final int length;
    private final boolean spoken;
    private final boolean brief;
    /** Những đỉnh đã viết đủ thuộc tính. Gặp lại thì chỉ cần gọi tên. */
    private final Set<Object> told = new HashSet<>();

    /**
     * @param rows số dòng tối đa của một bảng
     * @param length số ký tự tối đa của cả đoạn
     */
    public GraphText(Schema schema, int rows, int length) {
        this(schema, rows, length, false, false);
    }

    private GraphText(Schema schema, int rows, int length, boolean spoken, boolean brief) {
        this.schema = schema;
        this.rows = rows;
        this.length = length;
        this.spoken = spoken;
        this.brief = brief;
    }

    /**
     * Vừa đủ để làm một nguồn trong câu hỏi gửi cho mô hình. Số và ngày viết như người Việt vẫn đọc, vì mô hình sẽ chép
     * lại chúng.
     */
    public static GraphText full(Schema schema) {
        return new GraphText(schema, 60, 14_000, true, false);
    }

    /**
     * Như trên nhưng đỉnh chỉ gọi bằng tên, còn nhiều cạnh cùng loại giữa hai đỉnh thì gộp làm một: dùng khi bản đủ quá
     * dài, vì biết đủ các mối quan hệ đáng giá hơn biết đủ thuộc tính của vài đỉnh.
     */
    public static GraphText brief(Schema schema) {
        return new GraphText(schema, 200, 14_000, true, true);
    }

    /**
     * @param view đỉnh và cạnh, theo dạng gửi cho giao diện
     * @param centres bao nhiêu đỉnh đầu tiên là đỉnh được hỏi tới. Bản gọn cũng ghi đủ thuộc tính của chúng
     */
    public String graph(Map<?, ?> view, int centres) {
        Map<Object, String> names = new HashMap<>();
        Collection<?> edges = (Collection<?>) view.get("edges");
        Set<Object> joined = edges.stream()
                .map(edge -> (Map<?, ?>) edge)
                .flatMap(edge -> Stream.of(edge.get("source"), edge.get("target")))
                .collect(Collectors.toSet());
        StringBuilder text = new StringBuilder("Đỉnh:\n");
        int seen = 0;
        for (Object item : (Collection<?>) view.get("vertices")) {
            Map<?, ?> vertex = (Map<?, ?>) item;
            names.put(vertex.get("id"), name(vertex));
            // Đỉnh nào có cạnh thì tên nó đã nằm ở dòng của cạnh.
            if (seen++ < centres || !brief) {
                text.append("- ").append(vertex(vertex)).append('\n');
            } else if (!joined.contains(vertex.get("id"))) {
                text.append("- ").append(called(vertex)).append('\n');
            }
        }
        text.append("Cạnh:\n");
        Collection<List<Object>> lines = edges.stream()
                .collect(Collectors.groupingBy(
                        edge -> brief ? pair((Map<?, ?>) edge) : edge, LinkedHashMap::new, Collectors.<Object>toList()))
                .values();
        lines.forEach(same -> text.append("- ")
                .append(value(same.getFirst(), names))
                .append(more(same.size(), "cạnh"))
                .append('\n'));
        return cut(text.toString(), length);
    }

    private static List<Object> pair(Map<?, ?> edge) {
        return Arrays.asList(edge.get("source"), edge.get("label"), edge.get("target"));
    }

    private static String more(int count, String what) {
        return count == 1 ? "" : " (tất cả " + count + " " + what + " như vậy)";
    }

    /** @param view bảng kết quả của một câu truy vấn, theo dạng gửi cho giao diện */
    public String table(Map<?, ?> view) {
        Map<Object, String> names = new HashMap<>();
        collect(view.get("rows"), names);
        List<?> header = List.copyOf((Collection<?>) view.get("header"));
        List<?> all = List.copyOf((Collection<?>) view.get("rows"));
        if (all.isEmpty()) {
            return "(không có dòng nào)";
        }
        if (brief
                && all.stream()
                        .anyMatch(row -> header.stream().anyMatch(column -> isEdge(((Map<?, ?>) row).get(column))))) {
            return grouped(header, all, names);
        }
        String text = header.stream().map(String::valueOf).collect(Collectors.joining(" | ")) + "\n"
                + all.stream()
                        .limit(rows)
                        .map(row -> header.stream()
                                .map(column -> value(((Map<?, ?>) row).get(column), names))
                                .collect(Collectors.joining(" | ")))
                        .collect(Collectors.joining("\n"));
        return cut(all.size() > rows ? text + "\n" + MORE : text, length);
    }

    /**
     * Một người chuyển tiền cho cùng một người hai mươi lần thì chỉ cần một dòng: người đọc cần biết đủ những ai hơn là
     * đủ từng lần.
     */
    private String grouped(List<?> header, List<?> all, Map<Object, String> names) {
        Map<List<String>, List<Map<?, ?>>> groups = new LinkedHashMap<>();
        for (Object item : all) {
            Map<?, ?> row = (Map<?, ?>) item;
            groups.computeIfAbsent(
                            header.stream()
                                    .map(row::get)
                                    .filter(cell -> !isEdge(cell))
                                    .map(cell -> value(cell, names))
                                    .toList(),
                            _ -> new ArrayList<>())
                    .add(row);
        }
        String text = header.stream().map(String::valueOf).collect(Collectors.joining(" | ")) + "\n"
                + groups.values().stream()
                        .map(same -> header.stream()
                                        .map(column -> value(same.getFirst().get(column), names))
                                        .collect(Collectors.joining(" | "))
                                + more(same.size(), "dòng"))
                        .collect(Collectors.joining("\n"));
        return cut(text, length);
    }

    private static boolean isEdge(Object value) {
        return value instanceof Map<?, ?> edge && edge.containsKey("label") && edge.containsKey("source");
    }

    /** Tên của mọi đỉnh có mặt trong bảng, để cạnh cũng gọi hai đầu bằng tên. */
    private void collect(Object value, Map<Object, String> names) {
        switch (value) {
            case Map<?, ?> vertex
            when vertex.containsKey("label") && vertex.containsKey("properties") && !vertex.containsKey("source") ->
                names.put(vertex.get("id"), name(vertex));
            case Map<?, ?> map -> map.values().forEach(item -> collect(item, names));
            case Collection<?> items -> items.forEach(item -> collect(item, names));
            case null, default -> {}
        }
    }

    private String value(Object value, Map<Object, String> names) {
        return switch (value) {
            case Map<?, ?> edge
            when isEdge(edge) ->
                end(edge, "source", names) + " -[" + edge.get("label") + properties(edge, List.of()) + "]-> "
                        + end(edge, "target", names);
            case Map<?, ?> vertex
            when vertex.containsKey("label") && vertex.containsKey("properties") ->
                !brief && told.add(vertex.get("id")) ? vertex(vertex) : called(vertex);
            case Map<?, ?> map ->
                map.entrySet().stream()
                        .map(entry -> entry.getKey() + ": " + value(entry.getValue(), names))
                        .collect(Collectors.joining(", ", "{", "}"));
            case Collection<?> items ->
                items.stream().map(item -> value(item, names)).collect(Collectors.joining(", ", "[", "]"));
            case null -> "";
            default -> write(value);
        };
    }

    private String called(Map<?, ?> vertex) {
        return "(" + vertex.get("label") + ") " + name(vertex);
    }

    private String vertex(Map<?, ?> vertex) {
        VertexLabel label = schema.vertexLabel(String.valueOf(vertex.get("label")));
        // Kết quả thuật toán đã lưu chỉ làm câu trả lời rối thêm. Ai hỏi đúng thứ đó thì câu truy vấn đã lấy riêng nó
        // ra.
        Stream<String> computed = ((Map<?, ?>) vertex.get("properties"))
                .keySet().stream()
                        .map(String::valueOf)
                        .filter(name -> label.property(name).isEmpty());
        List<String> known = Stream.of(label.primaryKeys().stream(), label.displayFields().stream(), computed)
                .flatMap(names -> names)
                .toList();
        return called(vertex) + properties(vertex, known);
    }

    /**
     * Gọi đỉnh bằng những thuộc tính mà người dùng chọn làm tên. Tên có thể trùng nên kèm khóa chính trong ngoặc: "Trần
     * Văn Hùng (NV02)". Loại đỉnh không có khóa chính thì khóa là ID.
     */
    public String name(Map<?, ?> vertex) {
        VertexLabel label = schema.vertexLabel(String.valueOf(vertex.get("label")));
        Map<?, ?> properties = (Map<?, ?>) vertex.get("properties");
        String key = label.idStrategy() == IdStrategy.PRIMARY_KEY
                ? join(properties, label.primaryKeys())
                : shorten(vertex.get("id"));
        List<String> shown = label.displayFields();
        String name = shown.equals(label.primaryKeys()) ? "" : join(properties, shown);
        return name.isEmpty() ? key : name + " (" + key + ")";
    }

    private static String join(Map<?, ?> properties, List<String> keys) {
        return keys.stream()
                .map(properties::get)
                .filter(Objects::nonNull)
                .map(GraphText::shorten)
                .collect(Collectors.joining(", "));
    }

    private String end(Map<?, ?> edge, String side, Map<Object, String> names) {
        Object id = edge.get(side);
        String label = String.valueOf(edge.get(side + "_label"));
        return "(" + label + ") " + (names.containsKey(id) ? names.get(id) : key(label, id));
    }

    /**
     * ID ghép từ khóa chính có số của loại đỉnh đứng trước, "5:9000104394". Con số ấy không có nghĩa gì với người đọc
     * câu trả lời.
     */
    private String key(String label, Object id) {
        String text = shorten(id);
        return spoken && schema.vertexLabel(label).idStrategy() == IdStrategy.PRIMARY_KEY
                ? text.substring(text.indexOf(':') + 1)
                : text;
    }

    private String properties(Map<?, ?> element, Collection<String> without) {
        String text = ((Map<?, ?>) element.get("properties"))
                .entrySet().stream()
                        .filter(entry -> !without.contains(String.valueOf(entry.getKey())))
                        .map(entry -> entry.getKey() + ": " + write(entry.getValue()))
                        .collect(Collectors.joining(", "));
        return text.isEmpty() ? "" : " {" + text + "}";
    }

    private String write(Object value) {
        if (spoken && value instanceof String text) {
            return shorten(DATE.matcher(text).replaceFirst("$3/$2/$1 $4").replace(MIDNIGHT, ""));
        }
        if (!spoken || !(value instanceof Number number) || Math.abs(number.doubleValue()) < LONG_NUMBER) {
            return shorten(value);
        }
        NumberFormat format = NumberFormat.getInstance(VIETNAMESE);
        format.setMaximumFractionDigits(6);
        return format.format(number);
    }

    private static String shorten(Object value) {
        String text = String.valueOf(value).replaceAll("\\s+", " ");
        return text.length() <= LONGEST_VALUE ? text : text.substring(0, LONGEST_VALUE) + "…";
    }

    /** Cắt ở cuối một dòng, và nói rõ là đã cắt. */
    static String cut(String text, int length) {
        String all = text.strip();
        if (all.length() <= length) {
            return all;
        }
        int line = all.lastIndexOf('\n', length);
        return all.substring(0, line > 0 ? line : length) + "\n" + MORE;
    }
}
