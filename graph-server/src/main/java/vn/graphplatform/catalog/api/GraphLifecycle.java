package vn.graphplatform.catalog.api;

import vn.graphplatform.catalog.model.Graph;

/** Vòng đời của đồ thị, từ lúc tạo tới lúc xóa. */
public interface GraphLifecycle {
    Graph create(String space, String name, String nickname, String template);

    /** Chép schema, và cả đỉnh, cạnh nếu {@code data} là true. Bản gốc vẫn đọc ghi bình thường trong lúc chép. */
    Graph copy(Graph source, String space, String name, String nickname, boolean data);

    Graph rename(Graph graph, String nickname);

    /** Xóa hết dữ liệu và schema, đồ thị thì còn. */
    void clear(Graph graph);

    void delete(Graph graph);
}
