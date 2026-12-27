package vn.graphplatform.query.cypher.syntax;

import java.util.List;

/** Một mệnh đề của câu Cypher. Các phần không viết thì là null hoặc danh sách rỗng. */
public sealed interface Clause {
    public default boolean writes() {
        return true;
    }

    /** {@code MATCH} hoặc {@code OPTIONAL MATCH}, kèm điều kiện {@code WHERE} của nó. */
    record Match(boolean optional, List<Pattern> patterns, Expr where) implements Clause {
        @Override
        public boolean writes() {
            return false;
        }
    }

    /** {@code UNWIND list AS variable}: mỗi phần tử của danh sách thành một dòng. */
    record Unwind(Expr list, String variable) implements Clause {
        @Override
        public boolean writes() {
            return false;
        }
    }

    /** WITH hoặc RETURN. */
    record Project(
            boolean returning,
            boolean distinct,
            boolean everything,
            List<Column> columns,
            List<Order> order,
            Expr skip,
            Expr limit,
            Expr where)
            implements Clause {
        @Override
        public boolean writes() {
            return false;
        }
    }

    /** Một cột của WITH hoặc RETURN, ví dụ {@code p.tên AS người}. */
    record Column(String name, Expr value) {}

    /** Một tiêu chí sắp xếp sau {@code ORDER BY}. */
    record Order(Expr value, boolean descending) {}

    /** {@code CREATE}: thêm đỉnh và cạnh theo mẫu. */
    record Create(List<Pattern> patterns) implements Clause {}

    /** {@code MERGE}: có rồi thì dùng cái đang có, chưa có thì thêm, và gán khác nhau cho hai trường hợp đó. */
    record Merge(Pattern pattern, List<Assignment> onCreate, List<Assignment> onMatch) implements Clause {}

    /** SET, và cả REMOVE vì bỏ một thuộc tính cũng là gán null cho nó. */
    record Set(List<Assignment> items) implements Clause {}

    /**
     * @param key thuộc tính cần gán, hoặc null khi gán cả một Map
     * @param replace khi gán cả Map: có bỏ những thuộc tính không nằm trong Map không
     */
    record Assignment(Expr target, String key, Expr value, boolean replace) {}

    /** {@code DELETE} hoặc {@code DETACH DELETE}. Có {@code detach} thì xóa luôn các cạnh nối với đỉnh. */
    record Delete(boolean detach, List<Expr> elements) implements Clause {}

    /**
     * {@code CALL { … }}: chạy cả câu bên trong cho từng dòng.
     *
     * @param imports những biến bên ngoài mà câu bên trong thấy; null là viết theo kiểu cũ, lấy từ lệnh WITH đầu tiên
     */
    record Nested(Statement statement, List<String> imports) implements Clause {
        @Override
        public boolean writes() {
            return statement.writes();
        }
    }

    /** {@code CALL db.labels() YIELD label AS variable WHERE …} */
    record Listing(Procedure procedure, String variable, Expr where) implements Clause {
        @Override
        public boolean writes() {
            return false;
        }
    }

    /** Chạy câu, hay chỉ xem câu được chạy thế nào. */
    enum Mode {
        RUN,
        /** Chỉ cho biết câu sẽ chạy thế nào. */
        EXPLAIN,
        /** Chạy thật, và đo từng bước. */
        PROFILE
    }

    /** Cả câu. Có nhiều phần khi chúng được nối bằng UNION. */
    record Statement(List<List<Clause>> parts, boolean distinct, Mode mode) {
        public boolean writes() {
            return parts.stream().flatMap(List::stream).anyMatch(Clause::writes);
        }
    }
}
