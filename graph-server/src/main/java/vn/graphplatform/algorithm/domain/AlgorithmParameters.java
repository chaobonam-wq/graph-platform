package vn.graphplatform.algorithm.domain;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.ConditionText;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;

/**
 * Tham số của một lần chạy. Màn hình gửi số dưới dạng số hoặc chữ, bỏ hẳn những ô để trống, và gửi -1 khi không muốn
 * giới hạn.
 */
public final class AlgorithmParameters {
    private static final int LONGEST = 5000;

    private final LimitedGraphSession graph;
    private final Map<String, Object> values;

    public AlgorithmParameters(LimitedGraphSession graph, Map<String, Object> values) {
        this.graph = graph;
        this.values = values;
    }

    /** ID của đỉnh ghi trong ô này. */
    public Object vertex(String name) {
        return id(name, required(name));
    }

    /** Hai đỉnh khác nhau. */
    public List<Object> pair(String first, String second) {
        Object a = vertex(first);
        Object b = vertex(second);
        check(!a.equals(b), "'%s' và '%s' phải là hai đỉnh khác nhau", first, second);
        return List.of(a, b);
    }

    /** ID của các đỉnh ghi trong ô này, bỏ những đỉnh trùng nhau. */
    public List<Object> vertexList(String name) {
        return items(name).stream().map(item -> id(name, item)).distinct().toList();
    }

    /** Các đỉnh được chọn bằng ID, hoặc bằng loại và thuộc tính. */
    public List<Vertex> vertices(String name, int most) {
        AlgorithmParameters chosen = at(name);
        List<Object> ids = chosen.vertexList("ids");
        List<String> labels = chosen.texts("label");
        List<Condition> conditions = chosen.conditions();
        check(
                !ids.isEmpty() || !labels.isEmpty() || !conditions.isEmpty(),
                "Hãy nhập ID, loại hoặc thuộc tính để chọn đỉnh ở '%s'",
                name);
        List<Vertex> found = !ids.isEmpty()
                ? ids.stream().map(graph::vertex).toList()
                : search(new Search(labels, conditions), most + 1L);
        check(!found.isEmpty(), "Không có đỉnh nào khớp với '%s'", name);
        check(found.size() <= most, "'%s' chọn được tối đa %d đỉnh, hãy thêm điều kiện", name, most);
        return found;
    }

    /** Số bước, 1 nếu bỏ trống. */
    public int depth(String name) {
        return (int) whole(name, 1, 1, LONGEST);
    }

    /** Số lượng tối đa. Bỏ trống hoặc -1 là không giới hạn. */
    public long limit(String name) {
        long limit = whole(name, -1, -1, Long.MAX_VALUE);
        check(limit != 0, "'%s' phải lớn hơn 0, hoặc là -1 nếu không giới hạn", name);
        return limit == -1 ? Long.MAX_VALUE : limit;
    }

    public long whole(String name, long fallback, long least, long most) {
        Object raw = values.get(name);
        if (blank(raw)) {
            return fallback;
        }
        try {
            long number = new BigDecimal(raw.toString().strip()).longValueExact();
            if (number >= least && number <= most) {
                return number;
            }
        } catch (ArithmeticException | NumberFormatException e) {
            // Báo lỗi chung ở dưới.
        }
        throw bad(
                most == Long.MAX_VALUE ? "'%s' phải là số nguyên từ %d trở lên" : "'%s' phải là số nguyên từ %d đến %d",
                name,
                least,
                most);
    }

    /** Số thực lớn hơn 0 và không quá {@code most}. */
    public double real(String name, double fallback, double most) {
        double number = number(name, fallback);
        check(number > 0 && number <= most, "'%s' phải lớn hơn 0 và không quá %s", name, most);
        return number;
    }

    /** Trọng số của một cạnh, từ 0 trở lên. */
    public double weight(String name, double fallback) {
        double number = number(name, fallback);
        check(number >= 0 && number <= Double.MAX_VALUE, "'%s' phải là số từ 0 trở lên", name);
        return number;
    }

    private double number(String name, double fallback) {
        Object raw = values.get(name);
        if (blank(raw)) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw.toString().strip());
        } catch (NumberFormatException e) {
            throw bad("'%s' phải là số", name);
        }
    }

    public boolean flag(String name, boolean fallback) {
        Object raw = values.get(name);
        return blank(raw) ? fallback : Boolean.parseBoolean(raw.toString());
    }

    /** Chữ trong ô này, null nếu để trống. */
    public String text(String name) {
        Object raw = values.get(name);
        return blank(raw) ? null : raw.toString().strip();
    }

    public <E extends Enum<E>> E choice(String name, E fallback) {
        String text = text(name);
        if (text == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw bad("'%s' không nhận giá trị '%s'", name, text);
        }
    }

    /** Tên một thuộc tính kiểu số, null nếu để trống. */
    public String numberProperty(String name) {
        String property = text(name);
        if (property == null) {
            return null;
        }
        PropertyKey key = graph.schema().property(property);
        boolean number = switch (key.dataType()) {
            case BYTE, INT, LONG, FLOAT, DOUBLE -> key.cardinality() == PropertyKey.Cardinality.SINGLE;
            default -> false;
        };
        check(number, "Thuộc tính '%s' phải là một số", property);
        return property;
    }

    /** Nhóm tham số nằm bên trong ô này. */
    public AlgorithmParameters at(String name) {
        return new AlgorithmParameters(graph, map(name));
    }

    public List<AlgorithmParameters> list(String name) {
        return items(name).stream()
                .map(item -> new AlgorithmParameters(graph, asMap(name, item)))
                .toList();
    }

    /** Các cặp đỉnh, mỗi cặp là một mảng hai ID. */
    public List<List<Object>> pairs(String name) {
        return items(name).stream()
                .map(item -> {
                    check(
                            item instanceof Collection<?> pair && pair.size() == 2,
                            "'%s' phải gồm từng cặp hai đỉnh",
                            name);
                    return ((Collection<?>) item)
                            .stream().map(id -> id(name, id)).toList();
                })
                .toList();
    }

    /** Loại cạnh ghi trong ô này. */
    public EdgeLabel edgeLabel(String name) {
        return graph.schema().edgeLabel(required(name).toString().strip());
    }

    private Object id(String name, Object raw) {
        return graph.find(raw).map(Vertex::id).orElseThrow(() -> missing("Không có đỉnh '%s' ở '%s'", raw, name));
    }

    private Object required(String name) {
        Object raw = values.get(name);
        check(!blank(raw), "Chưa nhập '%s'", name);
        return raw;
    }

    private List<Vertex> search(Search search, long limit) {
        try (Stream<Vertex> found = graph.vertices(search)) {
            return found.limit(limit).toList();
        }
    }

    /** Tên các loại cạnh ghi ở ô {@code label} hoặc {@code labels}. Loại cha thì gồm mọi loại con. */
    public Set<String> edgeLabels() {
        Schema schema = graph.schema();
        return unique(Stream.of("label", "labels")
                .flatMap(name -> texts(name).stream())
                .flatMap(name -> {
                    List<EdgeLabel> family = schema.family(schema.edgeLabel(name));
                    check(!family.isEmpty(), "Loại cha '%s' chưa có loại con nào", name);
                    return family.stream();
                })
                .map(EdgeLabel::name));
    }

    /** Tên các loại đỉnh ghi ở ô {@code label}. */
    public Set<String> vertexLabels() {
        return unique(texts("label").stream()
                .map(name -> graph.schema().vertexLabel(name).name()));
    }

    private static Set<String> unique(Stream<String> names) {
        return new LinkedHashSet<>(names.toList());
    }

    /** Các điều kiện ghi ở ô {@code properties}, xem {@link ConditionText}. */
    public List<Condition> conditions() {
        return map("properties").entrySet().stream()
                .flatMap(entry ->
                        ConditionText.read(graph.schema().property(entry.getKey()), entry.getValue(), false).stream())
                .toList();
    }

    /** Các tên trong ô này, viết thành mảng hoặc cách nhau bằng dấu phẩy. */
    private List<String> texts(String name) {
        return items(name).stream()
                .map(Object::toString)
                .map(String::strip)
                .filter(text -> !text.isEmpty())
                .toList();
    }

    private List<Object> items(String name) {
        return switch (values.get(name)) {
            case null -> List.of();
            case Collection<?> items ->
                items.stream()
                        .filter(Objects::nonNull)
                        .<Object>map(item -> item)
                        .toList();
            case String text when text.isBlank() -> List.of();
            case String text -> Arrays.<Object>stream(text.split(",")).toList();
            case Object other -> List.of(other);
        };
    }

    private Map<String, Object> map(String name) {
        Object raw = values.get(name);
        return blank(raw) ? Map.of() : asMap(name, raw);
    }

    private static Map<String, Object> asMap(String name, Object raw) {
        check(raw instanceof Map, "'%s' không đúng dạng", name);
        Map<String, Object> map = new LinkedHashMap<>();
        ((Map<?, ?>) raw).forEach((key, value) -> map.put(key.toString(), value));
        return map;
    }

    private static boolean blank(Object raw) {
        return raw == null || raw instanceof String text && text.isBlank();
    }
}
