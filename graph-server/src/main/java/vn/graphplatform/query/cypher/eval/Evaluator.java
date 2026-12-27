package vn.graphplatform.query.cypher.eval;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.api.AlgorithmResults;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.Operator;
import vn.graphplatform.query.cypher.check.SemanticChecker;
import vn.graphplatform.query.cypher.match.ExpressionEvaluator;
import vn.graphplatform.query.cypher.match.PatternMatcher;
import vn.graphplatform.query.cypher.profile.ProfileMeter;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.Expr.Binary;
import vn.graphplatform.query.cypher.value.CypherValues;
import vn.graphplatform.query.cypher.value.Node;
import vn.graphplatform.query.cypher.value.QueryMemory;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;
import vn.graphplatform.query.model.Path;

/** Tính giá trị của biểu thức trên một dòng. */
public final class Evaluator implements ExpressionEvaluator {
    private final LimitedGraphSession data;
    private final PatternMatcher patternMatcher;
    private final QueryMemory queryMemory;
    private final Map<String, Pattern> regexes = new HashMap<>();
    private int values;
    private final LocalDateTime now;

    /** @param profileMeter đo từng bước, null là không cần */
    public Evaluator(LimitedGraphSession data, ProfileMeter profileMeter) {
        this.data = data;
        this.queryMemory = new QueryMemory();
        this.now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        this.patternMatcher = new PatternMatcher(data, this, profileMeter);
    }

    /**
     * Cho một luồng giúp việc: cùng thời điểm và cùng kế hoạch với luồng chính, nhưng đọc dữ liệu bằng phần của mình.
     */
    public Evaluator(Evaluator lead, LimitedGraphSession data, QueryMemory queryMemory) {
        this.data = data;
        this.queryMemory = queryMemory;
        this.now = lead.now;
        this.patternMatcher = new PatternMatcher(lead.patternMatcher, data, this);
    }

    public PatternMatcher matcher() {
        return patternMatcher;
    }

    public QueryMemory memory() {
        return queryMemory;
    }

    /** Điều kiện có đúng không. Null, tức là không biết, thì coi như không. */
    @Override
    public boolean test(Expr condition, Row row) {
        if (condition == null) {
            return true;
        }
        long mark = queryMemory.mark();
        boolean yes = Boolean.TRUE.equals(CypherValues.truth(value(condition, row)));
        queryMemory.back(mark);
        return yes;
    }

    @Override
    public Object value(Expr expr, Row row) {
        data.budget().step();
        return switch (expr) {
            case Expr.Literal literal -> literal.value();
            case Expr.Variable variable -> row.get(variable.name());
            case Expr.PropertyOf property -> property(value(property.owner(), row), property.key());
            case Expr.Item item -> item(value(item.list(), row), value(item.index(), row));
            case Expr.Slice slice -> queryMemory.made(slice(slice, row));
            case Expr.HasLabel test -> hasLabel(value(test.element(), row), test.labels());
            case Expr.ListOf list -> queryMemory.made(values(list.items(), row));
            case Expr.MapOf map -> queryMemory.made(values(map.entries(), row));
            case Expr.Projection projection -> queryMemory.made(projection(projection, row));
            case Expr.UnaryOf unary -> unary(unary.operator(), value(unary.operand(), row));
            case Expr.BinaryOf binary -> queryMemory.made(binary(binary, row));
            case Expr.Call call -> queryMemory.made(call(call, row));
            case Expr.Case choice -> choose(choice, row);
            case Expr.Comprehension comprehension -> comprehend(comprehension, row);
            case Expr.Quantified quantified -> quantify(quantified, row);
            case Expr.Reduce reduce -> {
                List<?> items = CypherValues.list(value(reduce.list(), row));
                long mark = queryMemory.mark();
                Object total = value(reduce.start(), row);
                for (Object item : items) {
                    total = queryMemory.back(
                            mark,
                            value(reduce.step(), row.with(reduce.total(), total).with(reduce.variable(), item)));
                }
                yield total;
            }
            case Expr.Subquery subquery -> queryMemory.made(patternMatcher.answer(subquery, row));
        };
    }

    @Override
    public Map<String, Object> values(Map<String, Expr> entries, Row row) {
        Map<String, Object> values = new LinkedHashMap<>();
        entries.forEach((key, value) -> values.put(key, value(value, row)));
        return values;
    }

    private List<Object> values(List<Expr> items, Row row) {
        List<Object> values = new ArrayList<>();
        for (Expr item : items) {
            values.add(value(item, row));
        }
        return values;
    }

    @Override
    public Object property(Object owner, String key) {
        return switch (owner) {
            case null -> null;
            case Node node -> SemanticChecker.isId(data.schema(), key) ? node.id() : stored(node.read(data), key);
            case Relationship relationship ->
                SemanticChecker.isId(data.schema(), key)
                        ? relationship.id().toString()
                        : stored(relationship.read(data), key);
            case Map<?, ?> map -> map.get(key);
            case LocalDateTime time ->
                (long)
                        switch (key) {
                            case "year" -> time.getYear();
                            case "month" -> time.getMonthValue();
                            case "day" -> time.getDayOfMonth();
                            case "hour" -> time.getHour();
                            case "minute" -> time.getMinute();
                            case "second" -> time.getSecond();
                            case "millisecond" -> time.getNano() / 1_000_000;
                            case "dayOfWeek" -> time.getDayOfWeek().getValue();
                            default -> throw bad("Ngày giờ không có phần '%s'", key);
                        };
            default -> throw bad("Không lấy được '.%s' từ %s", key, CypherValues.describe(owner));
        };
    }

    private Object stored(Element element, String key) {
        // Thuộc tính chưa khai báo thì gần như chắc chắn là gõ sai tên, nên báo lỗi thay vì trả về null.
        if (!AlgorithmResults.isResult(key)) {
            data.schema().property(key);
        }
        return CypherValues.of(element.properties().get(key));
    }

    private Object item(Object list, Object index) {
        if (list == null || index == null) {
            return null;
        }
        if (list instanceof List<?> items && index instanceof Long at) {
            long real = at < 0 ? at + items.size() : at;
            return real < 0 || real >= items.size() ? null : items.get((int) real);
        }
        if (list instanceof Map<?, ?> map && index instanceof String key) {
            return map.get(key);
        }
        if ((list instanceof Node || list instanceof Relationship) && index instanceof String key) {
            return properties(list).get(key);
        }
        throw bad("Không lấy được phần tử %s của %s", CypherValues.describe(index), CypherValues.describe(list));
    }

    private Object slice(Expr.Slice slice, Row row) {
        Object list = value(slice.list(), row);
        Object from = slice.from() == null ? (Object) 0L : value(slice.from(), row);
        Object to = slice.to() == null ? (Object) Long.MAX_VALUE : value(slice.to(), row);
        if (list == null || from == null || to == null) {
            return null;
        }
        if (!(list instanceof List<?> items) || !(from instanceof Long first) || !(to instanceof Long last)) {
            throw bad(
                    "Không cắt được %s từ %s tới %s",
                    CypherValues.describe(list), CypherValues.describe(from), CypherValues.describe(to));
        }
        long start = Math.clamp(first < 0 ? first + items.size() : first, 0, items.size());
        long end = Math.clamp(last < 0 ? last + items.size() : last, start, Math.max(start, items.size()));
        return items.subList((int) start, (int) end);
    }

    private Boolean hasLabel(Object element, List<String> labels) {
        return switch (element) {
            case null -> null;
            case Node node -> labels.contains(node.label());
            case Relationship relationship ->
                labels.contains(relationship.label())
                        || labels.contains(
                                data.schema().edgeLabel(relationship.label()).parentLabel());
            default -> throw bad("Chỉ đỉnh và cạnh mới có loại, còn đây là %s", CypherValues.describe(element));
        };
    }

    private Object projection(Expr.Projection projection, Row row) {
        Object owner = value(projection.owner(), row);
        if (owner == null) {
            return null;
        }
        Map<String, Object> picked = new LinkedHashMap<>();
        if (projection.all()) {
            picked.putAll(properties(owner));
        }
        projection.keys().forEach(key -> picked.put(key, property(owner, key)));
        picked.putAll(values(projection.entries(), row));
        return picked;
    }

    public Map<String, Object> properties(Object owner) {
        Map<?, ?> from = switch (owner) {
            case Node node -> node.read(data).properties();
            case Relationship relationship -> relationship.read(data).properties();
            case Map<?, ?> map -> map;
            case null, default ->
                throw bad("Cần đỉnh, cạnh hoặc Map, nhưng lại nhận được %s", CypherValues.describe(owner));
        };
        Map<String, Object> properties = new LinkedHashMap<>();
        from.forEach((key, item) -> properties.put((String) key, CypherValues.of(item)));
        return properties;
    }

    private static Object unary(Expr.Unary operator, Object value) {
        return switch (operator) {
            case IS_NULL -> value == null;
            case IS_NOT_NULL -> value != null;
            case NOT -> value == null ? null : (Object) !CypherValues.truth(value);
            case NEGATE ->
                switch (value) {
                    case null -> null;
                    case Long whole -> exact(() -> Math.negateExact(whole));
                    case Double real -> -real;
                    default -> throw bad("Không đổi dấu được %s", CypherValues.describe(value));
                };
        };
    }

    /*
     * Cypher có ba giá trị đúng sai: true, false và null là "không biết". Chỉ cần một vế false thì AND chắc chắn là
     * false, dù vế kia không biết; OR thì ngược lại.
     */
    private static Boolean and(Boolean left, Boolean right) {
        if (Boolean.FALSE.equals(left) || Boolean.FALSE.equals(right)) {
            return false;
        }
        return left == null || right == null ? null : Boolean.TRUE;
    }

    private static Boolean or(Boolean left, Boolean right) {
        if (Boolean.TRUE.equals(left) || Boolean.TRUE.equals(right)) {
            return true;
        }
        return left == null || right == null ? null : Boolean.FALSE;
    }

    private static Boolean xor(Boolean left, Boolean right) {
        return left == null || right == null ? null : Boolean.valueOf(!left.equals(right));
    }

    private Object binary(Expr.BinaryOf binary, Row row) {
        Object left = value(binary.left(), row);
        // Vế trái đã quyết định được kết quả thì không tính vế phải.
        if (binary.operator() == Binary.AND && Boolean.FALSE.equals(left)) {
            return false;
        }
        if (binary.operator() == Binary.OR && Boolean.TRUE.equals(left)) {
            return true;
        }
        Object right = value(binary.right(), row);
        return switch (binary.operator()) {
            case AND -> and(CypherValues.truth(left), CypherValues.truth(right));
            case OR -> or(CypherValues.truth(left), CypherValues.truth(right));
            case XOR -> xor(CypherValues.truth(left), CypherValues.truth(right));
            case EQ -> CypherValues.equal(left, right);
            case NEQ -> unary(Expr.Unary.NOT, CypherValues.equal(left, right));
            case LT -> compared(left, right, sign -> sign < 0);
            case LTE -> compared(left, right, sign -> sign <= 0);
            case GT -> compared(left, right, sign -> sign > 0);
            case GTE -> compared(left, right, sign -> sign >= 0);
            case STARTS_WITH -> left instanceof String a && right instanceof String b ? (Object) a.startsWith(b) : null;
            case ENDS_WITH -> left instanceof String a && right instanceof String b ? (Object) a.endsWith(b) : null;
            case CONTAINS -> left instanceof String a && right instanceof String b ? (Object) a.contains(b) : null;
            case REGEX ->
                left instanceof String a && right instanceof String b
                        ? (Object) regex(b).matcher(new Watched(a)).matches()
                        : null;
            case IN -> contains(right, left);
            case ADD, SUBTRACT, MULTIPLY, DIVIDE, MODULO, POWER ->
                left == null || right == null ? null : calculate(binary.operator(), left, right);
        };
    }

    private static Object compared(Object left, Object right, java.util.function.IntPredicate wanted) {
        Integer sign = CypherValues.compare(left, right);
        return sign == null ? null : (Object) wanted.test(sign);
    }

    private static Object contains(Object list, Object wanted) {
        if (list == null) {
            return null;
        }
        boolean unknown = false;
        for (Object item : CypherValues.list(list)) {
            Boolean same = CypherValues.equal(item, wanted);
            if (Boolean.TRUE.equals(same)) {
                return true;
            }
            unknown |= same == null;
        }
        return unknown ? null : (Object) false;
    }

    private static Object calculate(Binary operator, Object left, Object right) {
        if (operator == Binary.ADD) {
            if (left instanceof List<?> a) {
                return Functions.join(a, right instanceof List<?> b ? b : List.of(right));
            }
            if (right instanceof List<?> b) {
                return Functions.join(List.of(left), b);
            }
            if (left instanceof String || right instanceof String) {
                return Functions.join(CypherValues.text(left), CypherValues.text(right));
            }
        }
        if (!(left instanceof Number a) || !(right instanceof Number b)) {
            throw bad("Không tính được giữa %s và %s", CypherValues.describe(left), CypherValues.describe(right));
        }
        if (left instanceof Long x && right instanceof Long y && operator != Binary.POWER) {
            if (y == 0 && (operator == Binary.DIVIDE || operator == Binary.MODULO)) {
                throw bad("Không chia được cho 0");
            }
            return exact(() -> switch (operator) {
                case ADD -> Math.addExact(x, y);
                case SUBTRACT -> Math.subtractExact(x, y);
                case MULTIPLY -> Math.multiplyExact(x, y);
                case DIVIDE -> Math.divideExact(x, y);
                default -> x % y;
            });
        }
        double x = a.doubleValue();
        double y = b.doubleValue();
        return switch (operator) {
            case ADD -> x + y;
            case SUBTRACT -> x - y;
            case MULTIPLY -> x * y;
            case DIVIDE -> x / y;
            case MODULO -> x % y;
            default -> Math.pow(x, y);
        };
    }

    static Long exact(java.util.function.Supplier<Long> calculation) {
        try {
            return calculation.get();
        } catch (ArithmeticException e) {
            throw bad("Kết quả vượt quá khoảng của số nguyên");
        }
    }

    private Object call(Expr.Call call, Row row) {
        if (call.function().equals("coalesce")) {
            for (Expr argument : call.arguments()) {
                Object value = value(argument, row);
                if (value != null) {
                    return value;
                }
            }
            return null;
        }
        if (call.function().equals("search")) {
            Expr.PropertyOf property = (Expr.PropertyOf) call.arguments().getFirst();
            Object owner = value(property.owner(), row);
            Object words = value(call.arguments().getLast(), row);
            if (owner == null || words == null) {
                return null;
            }
            Element element = elementOf(owner);
            if (element == null || !(words instanceof String)) {
                throw bad("Hàm search() cần thuộc tính của đỉnh hoặc cạnh, và các từ cần tìm");
            }
            return data.matches(element, new Condition(property.key(), Operator.SEARCH, words));
        }
        List<Object> arguments = values(call.arguments(), row);
        if (call.function().equals("properties") || call.function().equals("keys")) {
            arguments.replaceAll(
                    value -> value instanceof Node || value instanceof Relationship ? properties(value) : value);
        }
        return Functions.call(call.function(), arguments, now);
    }

    private Object choose(Expr.Case choice, Row row) {
        Object subject = choice.subject() == null ? null : value(choice.subject(), row);
        for (Expr.When branch : choice.branches()) {
            boolean chosen = choice.subject() == null
                    ? test(branch.condition(), row)
                    : Boolean.TRUE.equals(CypherValues.equal(subject, value(branch.condition(), row)));
            if (chosen) {
                return value(branch.result(), row);
            }
        }
        return choice.otherwise() == null ? null : value(choice.otherwise(), row);
    }

    private Object comprehend(Expr.Comprehension comprehension, Row row) {
        Object list = value(comprehension.list(), row);
        if (list == null) {
            return null;
        }
        List<Object> results = new ArrayList<>();
        for (Object item : CypherValues.list(list)) {
            Row inner = row.with(comprehension.variable(), item);
            if (test(comprehension.where(), inner)) {
                long mark = queryMemory.mark();
                results.add(
                        comprehension.result() == null
                                ? item
                                : queryMemory.back(mark, value(comprehension.result(), inner)));
            }
        }
        return queryMemory.made(results);
    }

    private Object quantify(Expr.Quantified quantified, Row row) {
        Object list = value(quantified.list(), row);
        if (list == null) {
            return null;
        }
        int yes = 0;
        int no = 0;
        int unknown = 0;
        for (Object item : CypherValues.list(list)) {
            long mark = queryMemory.mark();
            Boolean answer = CypherValues.truth(value(quantified.where(), row.with(quantified.variable(), item)));
            queryMemory.back(mark);
            if (answer == null) {
                unknown++;
            } else if (answer) {
                yes++;
            } else {
                no++;
            }
        }
        return switch (quantified.quantifier()) {
            case ALL -> settled(no > 0, false, unknown, true);
            case ANY -> settled(yes > 0, true, unknown, false);
            case NONE -> settled(yes > 0, false, unknown, true);
            case SINGLE -> settled(yes > 1, false, unknown, yes == 1);
        };
    }

    /**
     * @param certain đã đủ để kết luận, dù còn phần tử không biết đúng sai
     * @param conclusion kết luận khi đó
     * @param otherwise câu trả lời khi mọi phần tử đều biết đúng sai
     */
    private static Boolean settled(boolean certain, boolean conclusion, int unknown, boolean otherwise) {
        if (certain) {
            return conclusion;
        }
        return unknown > 0 ? null : Boolean.valueOf(otherwise);
    }

    /** @return null nếu đó không phải đỉnh hay cạnh */
    private Element elementOf(Object value) {
        return switch (value) {
            case Node node -> node.read(data);
            case Relationship relationship -> relationship.read(data);
            case null, default -> null;
        };
    }

    private Pattern regex(String expression) {
        return regexes.computeIfAbsent(expression, text -> {
            try {
                return Pattern.compile(text);
            } catch (PatternSyntaxException e) {
                throw bad("Biểu thức chính quy '%s' viết sai: %s", text, e.getDescription());
            }
        });
    }

    /** Đổi giá trị sang kiểu mà kết quả của câu được phép có. */
    public Object plain(Object value) {
        data.budget().step();
        check(++values <= CypherValues.LONGEST, "Kết quả có hơn %d giá trị, hãy thu hẹp câu hỏi", CypherValues.LONGEST);
        return switch (value) {
            case Node node -> node.read(data);
            case Relationship relationship -> relationship.read(data);
            case Path path -> new Path(plain(path.steps()));
            case String text -> {
                queryMemory.keep(QueryMemory.size(text));
                yield text;
            }
            case List<?> items -> plain(items);
            case Map<?, ?> map -> {
                Map<String, Object> plain = new LinkedHashMap<>();
                map.forEach((key, item) -> plain.put((String) key, plain(item)));
                yield plain;
            }
            case null, default -> value;
        };
    }

    private List<Object> plain(List<?> items) {
        List<Object> plain = new ArrayList<>(items.size());
        for (Object item : items) {
            plain.add(plain(item));
        }
        return Collections.unmodifiableList(plain);
    }

    /** Chuỗi có tính giờ mỗi lần bị đọc, vì vài biểu thức chính quy có thể chạy gần như mãi mãi. */
    private final class Watched implements CharSequence {
        private final CharSequence text;

        Watched(CharSequence text) {
            this.text = text;
        }

        @Override
        public char charAt(int index) {
            data.budget().step();
            return text.charAt(index);
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new Watched(text.subSequence(start, end));
        }

        @Override
        public String toString() {
            return text.toString();
        }
    }
}
