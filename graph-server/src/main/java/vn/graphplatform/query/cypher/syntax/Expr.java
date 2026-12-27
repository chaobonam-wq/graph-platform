package vn.graphplatform.query.cypher.syntax;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Cây cú pháp của một biểu thức. */
public sealed interface Expr {
    /** Cùng biểu thức này, nhưng mỗi biểu thức con trực tiếp được đổi bằng {@code change}. */
    default Expr map(UnaryOperator<Expr> change) {
        return this;
    }

    /** Biểu thức nào có trong {@code names} thì đổi thành biến mang tên đó, kể cả khi nó nằm bên trong. */
    default Expr withNames(Map<Expr, String> names) {
        String name = names.get(this);
        return name != null ? new Variable(name) : map(child -> child.withNames(names));
    }

    /** Phép tính với một vế. */
    enum Unary {
        NOT,
        NEGATE,
        IS_NULL,
        IS_NOT_NULL
    }

    /** Phép tính với hai vế. */
    enum Binary {
        OR,
        XOR,
        AND,
        EQ,
        NEQ,
        LT,
        LTE,
        GT,
        GTE,
        STARTS_WITH,
        ENDS_WITH,
        CONTAINS,
        REGEX,
        IN,
        ADD,
        SUBTRACT,
        MULTIPLY,
        DIVIDE,
        MODULO,
        POWER
    }

    /** Bao nhiêu phần tử của danh sách phải đạt điều kiện: tất cả, ít nhất một, không cái nào, đúng một. */
    enum Quantifier {
        ALL,
        ANY,
        NONE,
        SINGLE
    }

    /** Cần biết gì về mẫu viết trong biểu thức. */
    enum Ask {
        /** Mẫu viết thẳng trong điều kiện, ví dụ {@code WHERE (a)-->(b)}. Không được đặt thêm biến mới. */
        PREDICATE,
        EXISTS,
        COUNT,
        /** {@code [(a)-->(b) | b.tên]} */
        LIST,
        /** {@code allShortestPaths((a)-[*]-(b))} viết như một giá trị. Cũng không được đặt thêm biến mới. */
        PATHS
    }

    /** Một giá trị viết thẳng trong câu, ví dụ {@code 'An'} hoặc {@code 18}. */
    record Literal(Object value) implements Expr {}

    /** Một biến, ví dụ {@code p}. */
    record Variable(String name) implements Expr {}

    /** Một thuộc tính, ví dụ {@code p.tên}. */
    record PropertyOf(Expr owner, String key) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new PropertyOf(change.apply(owner), key);
        }
    }

    /** Một phần tử của danh sách hoặc của Map, ví dụ {@code list[0]}. */
    record Item(Expr list, Expr index) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Item(change.apply(list), change.apply(index));
        }
    }

    /** {@code from} và {@code to} có thể null. */
    record Slice(Expr list, Expr from, Expr to) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Slice(change.apply(list), optional(from, change), optional(to, change));
        }
    }

    /** Kiểm tra loại, ví dụ {@code p:người}. */
    record HasLabel(Expr element, List<String> labels) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new HasLabel(change.apply(element), labels);
        }
    }

    /** Một danh sách, ví dụ {@code [1, 2, 3]}. */
    record ListOf(List<Expr> items) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new ListOf(items.stream().map(change).toList());
        }
    }

    /** Một Map, ví dụ {@code {tên: 'An', tuổi: 18}}. */
    record MapOf(Map<String, Expr> entries) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new MapOf(Expr.map(entries, change));
        }
    }

    /** {@code n {.tên, .*, tổng: x}} */
    record Projection(Expr owner, boolean all, List<String> keys, Map<String, Expr> entries) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Projection(change.apply(owner), all, keys, Expr.map(entries, change));
        }
    }

    /** Phép tính với một vế, ví dụ {@code NOT a} hoặc {@code a IS NULL}. */
    record UnaryOf(Unary operator, Expr operand) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new UnaryOf(operator, change.apply(operand));
        }
    }

    /** Phép tính với hai vế, ví dụ {@code a + b} hoặc {@code a >= b}. */
    record BinaryOf(Binary operator, Expr left, Expr right) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new BinaryOf(operator, change.apply(left), change.apply(right));
        }
    }

    /** Gọi hàm, tên viết thường. {@code count(*)} là hàm count không có đối số. */
    record Call(String function, boolean distinct, List<Expr> arguments) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Call(function, distinct, arguments.stream().map(change).toList());
        }
    }

    /** {@code subject} và {@code otherwise} có thể null. */
    record Case(Expr subject, List<When> branches, Expr otherwise) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Case(
                    optional(subject, change),
                    branches.stream()
                            .map(when -> new When(change.apply(when.condition), change.apply(when.result)))
                            .toList(),
                    optional(otherwise, change));
        }
    }

    /** Một nhánh {@code WHEN condition THEN result} của CASE. */
    record When(Expr condition, Expr result) {}

    /** {@code [x IN list WHERE … | …]}, hai phần sau có thể null. */
    record Comprehension(String variable, Expr list, Expr where, Expr result) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Comprehension(variable, change.apply(list), optional(where, change), optional(result, change));
        }
    }

    /** Xét cả danh sách, ví dụ {@code all(x IN list WHERE x > 0)}. */
    record Quantified(Quantifier quantifier, String variable, Expr list, Expr where) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Quantified(quantifier, variable, change.apply(list), change.apply(where));
        }
    }

    /** Gộp danh sách thành một giá trị, ví dụ {@code reduce(tổng = 0, x IN list | tổng + x)}. */
    record Reduce(String total, Expr start, String variable, Expr list, Expr step) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Reduce(total, change.apply(start), variable, change.apply(list), change.apply(step));
        }
    }

    /** Tìm mẫu ngay trong biểu thức. {@code where} và {@code result} có thể null. */
    record Subquery(Ask ask, List<Pattern> patterns, Expr where, Expr result) implements Expr {
        @Override
        public Expr map(UnaryOperator<Expr> change) {
            return new Subquery(
                    ask,
                    patterns.stream().map(pattern -> pattern.map(change)).toList(),
                    optional(where, change),
                    optional(result, change));
        }
    }

    static Map<String, Expr> map(Map<String, Expr> entries, UnaryOperator<Expr> change) {
        Map<String, Expr> changed = new LinkedHashMap<>();
        entries.forEach((key, value) -> changed.put(key, change.apply(value)));
        return changed;
    }

    private static Expr optional(Expr expr, UnaryOperator<Expr> change) {
        return expr == null ? null : change.apply(expr);
    }
}
