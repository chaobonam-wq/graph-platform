package vn.graphplatform.query.api;

import java.util.List;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.model.QueryPlan;

/** Hiểu và chạy một ngôn ngữ truy vấn. */
public interface QueryEngine {
    Language language();

    /**
     * Chạy câu và đưa từng dòng kết quả cho {@code output}. Kết quả chỉ gồm Vertex và Edge của miền element,
     * {@link Path}, List, Map có khóa là chữ, và các giá trị thường.
     */
    void run(LimitedGraphSession graph, Query query, Output output);

    /** Như {@link GraphQueries#verify}. */
    Query verify(LimitedGraphSession graph, Query query);

    /** Nơi nhận kết quả, từng dòng một, để câu trả về nhiều dòng không phải nằm hết trong bộ nhớ. */
    interface Output {
        /** Đặt tên cột, gọi trước dòng đầu tiên. Không gọi thì mỗi dòng chỉ có một giá trị không tên. */
        void columns(List<String> names);

        /** Trả về false khi đã đủ kết quả; từ đó các dòng gửi thêm đều bị bỏ qua. */
        boolean row(List<Object> values);

        /** Câu được chạy thế nào, khi người viết hỏi bằng EXPLAIN hoặc PROFILE. */
        default void plan(QueryPlan plan) {}
    }
}
