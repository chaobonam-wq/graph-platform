package vn.graphplatform.query.cypher.eval;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import vn.graphplatform.query.cypher.check.AggregateCalls;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Token;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.shared.text.Names;

/** Các hàm có sẵn. Trừ coalesce, hàm nào nhận một đối số null thì trả về null. */
public final class Functions {
    /**
     * Các dấu cộng đôi là để không thử lại: thiếu chúng thì một chuỗi toàn chữ số dài 100.000 ký tự chạy hơn một phút.
     */
    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d++(\\.\\d*+)?|\\.\\d++)([eE][+-]?\\d++)?");

    private record Definition(int least, int most, Function<List<Object>, Object> body) {}

    private static final Map<String, Definition> ALL = new HashMap<>();

    static {
        // Đỉnh, cạnh, đường đi
        one(
                "id",
                element -> element instanceof Relationship relationship
                        ? relationship.id().toString()
                        : ((Node) element).id());
        one(
                "elementid",
                element -> element instanceof Relationship
                        ? CypherValues.text(element)
                        : CypherValues.text((Node) element));
        one("labels", node -> List.of(((Node) node).label()));
        one("type", link -> ((Relationship) link).label());
        one("startnode", link -> ((Relationship) link).source());
        one("endnode", link -> ((Relationship) link).target());
        // Hai hàm này nhận cả đỉnh và cạnh: Evaluator đã đổi chúng thành Map thuộc tính.
        one("properties", properties -> new LinkedHashMap<>((Map<?, ?>) properties));
        one("keys", properties -> List.copyOf(((Map<?, ?>) properties).keySet()));
        one(
                "nodes",
                path -> ((Path) path)
                        .steps().stream().filter(Node.class::isInstance).toList());
        one(
                "relationships",
                path -> ((Path) path)
                        .steps().stream().filter(Relationship.class::isInstance).toList());
        one("length", path -> (long) ((Path) path).steps().size() / 2);

        // Danh sách
        one("size", value -> (long) (value instanceof String text ? text.length() : ((List<?>) value).size()));
        one("isempty", value -> switch (value) {
            case String text -> text.isEmpty();
            case Map<?, ?> map -> map.isEmpty();
            default -> ((List<?>) value).isEmpty();
        });
        one("head", list -> ((List<?>) list).isEmpty() ? null : ((List<?>) list).getFirst());
        one("last", list -> ((List<?>) list).isEmpty() ? null : ((List<?>) list).getLast());
        one("tail", list -> ((List<?>) list).isEmpty() ? list : ((List<?>) list).subList(1, ((List<?>) list).size()));
        one(
                "reverse",
                value -> value instanceof String text
                        ? new StringBuilder(text).reverse().toString()
                        : ((List<?>) value).reversed());
        define("range", 2, 3, a -> range((Long) a.get(0), (Long) a.get(1), a.size() > 2 ? (Long) a.get(2) : 1));

        // Đổi kiểu
        one("tostring", CypherValues::text);
        one("tointeger", Functions::integer);
        one("tofloat", Functions::real);
        one(
                "toboolean",
                value -> value instanceof Boolean
                        ? value
                        : switch (((String) value).strip().toLowerCase(Locale.ROOT)) {
                            case "true" -> true;
                            case "false" -> false;
                            default -> null;
                        });

        // Chữ
        text("toupper", text -> text.toUpperCase(Locale.ROOT));
        text("upper", text -> text.toUpperCase(Locale.ROOT));
        text("tolower", text -> text.toLowerCase(Locale.ROOT));
        text("lower", text -> text.toLowerCase(Locale.ROOT));
        text("trim", String::strip);
        text("ltrim", String::stripLeading);
        text("rtrim", String::stripTrailing);
        define(
                "substring",
                2,
                3,
                a -> cut((String) a.get(0), (Long) a.get(1), a.size() > 2 ? (Long) a.get(2) : Long.MAX_VALUE));
        define("left", 2, 2, a -> cut((String) a.get(0), 0, (Long) a.get(1)));
        define("right", 2, 2, a -> {
            String text = (String) a.get(0);
            return cut(text, Math.max(0, text.length() - (Long) a.get(1)), Long.MAX_VALUE);
        });
        define("replace", 3, 3, a -> replace((String) a.get(0), (String) a.get(1), (String) a.get(2)));
        define("split", 2, 2, a -> List.of((Object[]) ((String) a.get(0)).split(Pattern.quote((String) a.get(1)), -1)));

        // Số
        one("abs", number -> number instanceof Long whole ? (Object) Math.absExact(whole) : Math.abs((Double) number));
        one("sign", number -> (long) Math.signum(((Number) number).doubleValue()));
        define("round", 1, 2, a -> {
            double scale = Math.pow(10, a.size() > 1 ? ((Long) a.get(1)).doubleValue() : 0);
            return Math.floor(((Number) a.get(0)).doubleValue() * scale + 0.5) / scale;
        });
        math("ceil", Math::ceil);
        math("floor", Math::floor);
        math("sqrt", Math::sqrt);
        math("exp", Math::exp);
        math("log", Math::log);
        math("log10", Math::log10);
        math("sin", Math::sin);
        math("cos", Math::cos);
        math("tan", Math::tan);
        math("asin", Math::asin);
        math("acos", Math::acos);
        math("atan", Math::atan);
        define("atan2", 2, 2, a -> Math.atan2(((Number) a.get(0)).doubleValue(), ((Number) a.get(1)).doubleValue()));
        define("pi", 0, 0, a -> Math.PI);
        define("e", 0, 0, a -> Math.E);
        define("rand", 0, 0, a -> ThreadLocalRandom.current().nextDouble());
        define("randomuuid", 0, 0, a -> UUID.randomUUID().toString());

        // Ngày giờ. Không có đối số thì là lúc bắt đầu chạy câu.
        define("date", 0, 1, a -> time(a.getFirst()).toLocalDate().atStartOfDay());
        define("datetime", 0, 1, a -> time(a.getFirst()));
        define("localdatetime", 0, 1, a -> time(a.getFirst()));
        define(
                "timestamp",
                0,
                0,
                a -> time(a.getFirst())
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli());
    }

    private Functions() {}

    /** Kiểm tra tên hàm và số đối số ngay khi đọc câu. */
    public static void verify(Token at, String name, boolean distinct, List<Expr> arguments) {
        if (AggregateCalls.isAggregate(name)) {
            if (arguments.size() != 1) {
                throw at.wrong("hàm %s() cần đúng một giá trị", name);
            }
            return;
        }
        if (distinct) {
            throw at.wrong("chỉ dùng DISTINCT được trong các hàm gộp như count, collect");
        }
        if (name.equals("search")) {
            if (arguments.size() != 2 || !(arguments.getFirst() instanceof Expr.PropertyOf)) {
                throw at.wrong("hàm search() cần một thuộc tính và các từ cần tìm, ví dụ search(n.tên, 'nguyễn')");
            }
            return;
        }
        if (name.equals("coalesce")) {
            if (arguments.isEmpty()) {
                throw at.wrong("hàm coalesce() cần ít nhất một giá trị");
            }
            return;
        }
        Definition function = ALL.get(name);
        if (function == null) {
            throw at.wrong("không có hàm %s()%s", name, Names.hint(name, ALL.keySet()));
        }
        if (arguments.size() < function.least || arguments.size() > function.most) {
            throw at.wrong(
                    "hàm %s() cần %s giá trị, nhưng nhận được %d",
                    name,
                    function.least == function.most ? "" + function.least : function.least + " tới " + function.most,
                    arguments.size());
        }
    }

    static Object call(String name, List<Object> arguments, LocalDateTime now) {
        if (arguments.contains(null)) {
            return null;
        }
        try {
            return ALL.get(name).body.apply(arguments.isEmpty() ? List.of(now) : arguments);
        } catch (ClassCastException e) {
            throw bad(
                    "Hàm %s() không dùng được với %s",
                    name,
                    String.join(
                            ", ", arguments.stream().map(CypherValues::describe).toList()));
        } catch (ArithmeticException e) {
            throw bad("Hàm %s() cho kết quả vượt quá khoảng của số nguyên", name);
        }
    }

    static List<Object> join(List<?> first, List<?> second) {
        check(
                first.size() + second.size() <= CypherValues.LONGEST,
                "Danh sách dài hơn %d phần tử",
                CypherValues.LONGEST);
        List<Object> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    static String join(String first, String second) {
        check(first.length() + second.length() <= CypherValues.LONGEST, "Chuỗi dài hơn %d ký tự", CypherValues.LONGEST);
        return first + second;
    }

    private static void define(String name, int least, int most, Function<List<Object>, Object> body) {
        ALL.put(name, new Definition(least, most, body));
    }

    private static void one(String name, UnaryOperator<Object> body) {
        define(name, 1, 1, arguments -> body.apply(arguments.getFirst()));
    }

    private static void text(String name, UnaryOperator<String> body) {
        one(name, value -> body.apply((String) value));
    }

    private static void math(String name, DoubleUnaryOperator body) {
        one(name, value -> body.applyAsDouble(((Number) value).doubleValue()));
    }

    private static List<Object> range(long from, long to, long step) {
        check(step != 0, "Bước nhảy của range() không được bằng 0");
        double size = Math.floor(((double) to - from) / step) + 1;
        check(size <= CypherValues.LONGEST, "range() tạo ra nhiều hơn %d số", CypherValues.LONGEST);
        List<Object> numbers = new ArrayList<>();
        for (long i = 0; i < size; i++) {
            numbers.add(from + i * step);
        }
        return numbers;
    }

    private static Object integer(Object value) {
        if (value instanceof Boolean flag) {
            return flag ? 1L : 0L;
        }
        if (value instanceof Long) {
            return value;
        }
        Object number = value instanceof String ? real(value) : value;
        if (value instanceof String text && text.strip().matches("[+-]?\\d{1,18}")) {
            return Long.valueOf(text.strip());
        }
        return number == null || Double.isNaN((Double) number) ? null : (Object) ((Double) number).longValue();
    }

    private static Object real(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        String text = ((String) value).strip();
        return NUMBER.matcher(text).matches() ? Double.valueOf(text) : null;
    }

    private static String cut(String text, long start, long length) {
        check(start >= 0 && length >= 0, "Vị trí và độ dài khi cắt chuỗi không được âm");
        int from = (int) Math.min(start, text.length());
        return text.substring(from, (int) (from + Math.min(length, text.length() - from)));
    }

    private static String replace(String text, String old, String now) {
        if (old.isEmpty()) {
            return text;
        }
        long times = Arrays.stream(text.split(Pattern.quote(old), -1)).count() - 1;
        check(
                text.length() + times * (now.length() - old.length()) <= CypherValues.LONGEST,
                "Chuỗi dài hơn %d ký tự",
                CypherValues.LONGEST);
        return text.replace(old, now);
    }

    private static LocalDateTime time(Object value) {
        LocalDateTime time = CypherValues.date(value);
        if (time == null) {
            throw new ClassCastException();
        }
        return time;
    }
}
