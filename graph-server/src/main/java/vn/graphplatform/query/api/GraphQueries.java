package vn.graphplatform.query.api;

import java.util.List;
import java.util.Map;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.task.model.Task;

/** Chạy câu Gremlin và Cypher. */
public interface GraphQueries {
    /** Một câu hay dùng mà người hiện tại đã lưu. */
    record Example(String name, String content) {}

    /**
     * Chạy một câu chỉ được đọc, ví dụ câu do AI viết. Câu có ghi bị từ chối trước khi chạy; và vì cả câu chạy trong
     * giao dịch chỉ đọc nên dù lọt qua chỗ kiểm tra thì cũng không ghi được gì.
     */
    Map<String, Object> read(Graph graph, Query query);

    /**
     * Xem câu do AI viết mà không chạy. Báo lỗi nếu câu viết sai, có ghi dữ liệu, hoặc chắc chắn không ra gì với schema
     * này.
     *
     * @return câu nên chạy: chính câu đó, hoặc câu đã được xoay lại mũi tên cho đúng chiều cạnh
     */
    Query verify(Graph graph, Query query);

    /** Những câu người hiện tại đã lưu cho đồ thị này, mới đứng trước. */
    List<Example> examples(Graph graph, Language language);

    Task submit(Graph graph, Query query);
}
