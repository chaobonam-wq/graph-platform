package vn.graphplatform.graphdata.api;

import java.util.Iterator;
import java.util.List;
import java.util.function.LongConsumer;
import vn.graphplatform.catalog.model.Graph;

/** Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị. */
public interface AlgorithmResults {
    /** Mỗi đồ thị giữ lại chừng này kết quả mới nhất. */
    int KEEP = 20;
    /** Kết quả hiện trên đỉnh như một thuộc tính, tên là dấu này rồi tới tên thuật toán. */
    String MARK = "~";

    /**
     * Kết quả mang tên này không phải để đọc: mỗi dòng là vector của một đỉnh, dùng để tìm đỉnh giống nhau. Mỗi đồ thị
     * giữ đúng một bản mới nhất, dù sau đó có thêm bao nhiêu kết quả khác.
     */
    String VECTORS = "fastrp";

    /** Thuộc tính này là kết quả thuật toán, không phải thuộc tính người dùng khai báo. */
    static boolean isResult(String property) {
        return property.startsWith(MARK);
    }

    /**
     * Một dòng kết quả.
     *
     * @param value số, chữ hoặc danh sách ID đỉnh
     */
    record Row(Object vertex, Object value) {}

    /**
     * @param rows số dòng, -1 nếu chưa ghi xong
     * @param whole người chạy xem được cả đồ thị. Nếu không thì điểm chỉ tính từ phần họ thấy, không đem cho người khác
     *     xem
     */
    record Head(long id, String name, boolean onVertices, long rows, boolean whole) {}

    /**
     * Ghi một kết quả, thay cho kết quả cũ cùng số hiệu nếu có. Ghi theo từng đợt; chưa ghi xong thì chưa ai thấy.
     *
     * @param onVertices mỗi đỉnh chỉ có một giá trị, nên hiện được trên đỉnh
     * @param done được báo tổng số dòng đã ghi sau mỗi đợt
     */
    void save(Graph graph, long id, String name, boolean onVertices, Iterator<Row> rows, LongConsumer done);

    /** Kết quả này, null nếu không còn hoặc chưa ghi xong. */
    Head find(Graph graph, long id);

    /** Các vector mới nhất, null nếu chưa có. */
    Head vectors(Graph graph);

    /** Vị trí vector, -1 nếu chưa ghi xong, không phải bộ vector hoặc không có đỉnh này. */
    long position(Graph graph, long id, Object vertex);

    /** Các dòng theo đúng thứ tự lúc ghi. Rỗng khi kết quả chưa ghi xong hoặc đã bị gỡ. */
    List<Row> rows(Graph graph, long id, long from, int size);

    void delete(Graph graph, long id);
}
