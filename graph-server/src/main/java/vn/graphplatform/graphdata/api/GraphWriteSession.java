package vn.graphplatform.graphdata.api;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.graphdata.model.Vertex;

/** Sửa một đồ thị. Mọi thay đổi trong một lần {@link GraphDataService#write} được hết hoặc không được gì. */
public interface GraphWriteSession extends GraphReadSession {
    /**
     * Từ đây chỉ kiểm tra thuộc tính bắt buộc ở cuối giao dịch. Câu truy vấn cần như vậy, vì nó có thể tạo đỉnh ở một
     * mệnh đề rồi mới gán thuộc tính ở mệnh đề sau.
     */
    void completeLater();

    /**
     * Từ đây nhận cả ID đưa vào cho những loại đỉnh mà bình thường tự sinh ID. Cần khi ID đã được cấp và ghi nhớ ở nơi
     * khác từ trước, để làm lại một việc dở thì gặp lại đúng đỉnh cũ.
     */
    void keepIds();

    /**
     * Thêm đỉnh, hoặc thay toàn bộ thuộc tính nếu đã có đỉnh mang ID này.
     *
     * @param id chỉ cần với loại đỉnh do người dùng tự đặt ID, còn lại để null
     */
    Vertex addVertex(String labelName, Object id, Map<String, ?> values);

    Vertex addVertex(String labelName, Object id, Map<String, ?> values, IfExists rule);

    /**
     * Giữ đỉnh này cho tới hết giao dịch. Cần gọi trước khi đọc một giá trị rồi ghi lại giá trị tính từ nó, ví dụ cộng
     * thêm 1, nếu không hai người cùng làm thì mất một lần cộng.
     */
    void holdVertex(Object id);

    /** Như {@link #holdVertex}, với cạnh. */
    void holdEdge(EdgeId id);

    /** Sửa những thuộc tính có trong {@code changes}, giá trị null là bỏ thuộc tính đó. */
    Vertex updateVertex(Object id, Map<String, ?> changes);

    /** Ghi thuộc tính OLAP cho một đỉnh có sẵn, giá trị null là bỏ. Không đụng tới thuộc tính thường của đỉnh đó. */
    Vertex writeOlap(Object id, Map<String, ?> values);

    /** Xóa đỉnh cùng mọi cạnh của nó. Trả về false nếu không có đỉnh này. */
    boolean removeVertex(Object id);

    /** Nối hai đỉnh, hoặc thay toàn bộ thuộc tính nếu cạnh này đã có. */
    Edge addEdge(String labelName, Object source, Object target, Map<String, ?> values);

    Edge addEdge(String labelName, Object source, Object target, Map<String, ?> values, IfExists rule);

    /** Sửa những thuộc tính có trong {@code changes}, giá trị null là bỏ thuộc tính đó. */
    Edge updateEdge(EdgeId id, Map<String, ?> changes);

    /**
     * Thêm đỉnh nếu chưa có. Có rồi thì chỉ đụng tới những thuộc tính nằm trong {@code values}.
     *
     * @param rules cách gộp từng thuộc tính, không nói thì là ghi đè
     */
    Vertex mergeVertex(String labelName, Object id, Map<String, ?> values, Map<String, Merge> rules);

    /** Như {@link #mergeVertex}, với cạnh. */
    Edge mergeEdge(String labelName, Object source, Object target, Map<String, ?> values, Map<String, Merge> rules);

    /**
     * Làm thử một việc nhỏ trong giao dịch này. Dữ liệu không hợp lệ thì chỉ bỏ phần của việc này, những gì ghi trước
     * đó vẫn còn. Không có quyền thì cả giao dịch dừng, vì những việc sau cũng sẽ như vậy.
     *
     * @return câu báo lỗi, hoặc null nếu được
     */
    String attempt(Runnable work);

    /**
     * Chia việc cho nhiều luồng, mỗi luồng sửa một phần của đồ thị. Tất cả vẫn là một giao dịch: được hết hoặc không
     * được gì. Phần này không thấy phần kia vừa ghi gì; hai phần sửa cùng một đỉnh hoặc cạnh thì cả giao dịch được chạy
     * lại từ đầu, nên người gọi phải chia sao cho không trùng.
     */
    <P, T> List<T> together(List<P> pieces, BiFunction<GraphWriteSession, P, T> work);

    /** Đọc một ghi chú và giữ nó tới hết giao dịch, không ai khác đổi được. Null là chưa có. */
    String holdNote(String name);

    /** Lưu một ghi chú nhỏ cùng lúc với dữ liệu: dữ liệu ghi được thì ghi chú cũng ghi được, và ngược lại. */
    void note(String name, String content);

    /** Trả về false nếu không có cạnh này. */
    boolean removeEdge(EdgeId id);
}
