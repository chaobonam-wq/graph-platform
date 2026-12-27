package vn.graphplatform.algorithm.olap.engine;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;

/** Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa. */
@Component
public class CypherFilter {
    private final QueryEngine engine;

    CypherFilter(List<QueryEngine> engines) {
        this.engine = engines.stream()
                .filter(one -> one.language() == Language.CYPHER)
                .findFirst()
                .orElseThrow();
    }

    /** Lấy những đỉnh thỏa điều kiện, trong đó {@code n} là đỉnh. */
    void vertices(LimitedGraphSession view, String condition, Consumer<Vertex> found) {
        select(view, "MATCH (n) WHERE " + condition + "\nRETURN n", Vertex.class, found);
    }

    /** Lấy những cạnh thỏa điều kiện, trong đó {@code r} là cạnh. */
    void edges(LimitedGraphSession view, String condition, Consumer<Edge> found) {
        select(view, "MATCH ()-[r]->() WHERE " + condition + "\nRETURN r", Edge.class, found);
    }

    private <T> void select(LimitedGraphSession view, String text, Class<T> type, Consumer<T> found) {
        run(view, text, names -> {}, row -> {
            check(
                    type.isInstance(row.getFirst()),
                    "Chỉ được viết điều kiện, không viết thêm phần khác của câu truy vấn");
            found.accept(type.cast(row.getFirst()));
            return true;
        });
    }

    /** @param row nhận từng dòng kết quả, trả về false thì dừng */
    void run(LimitedGraphSession view, String text, Consumer<List<String>> columns, Predicate<List<Object>> row) {
        engine.run(view, new Query(Language.CYPHER, text, null), new QueryEngine.Output() {
            private boolean enough;

            @Override
            public void columns(List<String> names) {
                columns.accept(names);
            }

            @Override
            public boolean row(List<Object> values) {
                enough = enough || !row.test(values);
                return !enough;
            }
        });
    }
}
