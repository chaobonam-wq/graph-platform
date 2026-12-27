package vn.graphplatform.graphdata.api;

import java.util.List;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.EdgeId;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.ResultSlice;
import vn.graphplatform.graphdata.model.Search;
import vn.graphplatform.graphdata.model.SearchEstimate;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;

/**
 * Đọc một đồ thị. Chỉ dùng được bên trong {@link GraphDataService#read} hoặc {@link GraphDataService#write}; các
 * {@link Stream} trả ra cũng vậy, và chúng đọc tới đâu lấy tới đó chứ không nạp hết vào bộ nhớ.
 */
public interface GraphReadSession {
    /** Phần schema người đang đọc được biết. */
    Schema schema();

    /** Người đang đọc có xem được mọi loại không. */
    boolean whole();

    /** Đỉnh có ID này, hoặc null. */
    Vertex vertex(Object id);

    /** Cạnh có ID này, hoặc null. */
    Edge edge(EdgeId id);

    /**
     * Các cạnh gắn với một đỉnh. Cạnh nối đỉnh với chính nó xuất hiện hai lần nếu hỏi cả hai chiều.
     *
     * @param labels tên các loại cạnh, rỗng là mọi loại; loại cha thì gồm mọi loại con
     */
    Stream<Edge> edges(Object vertex, Direction direction, List<String> labels);

    Stream<Vertex> vertices(Search search);

    /** @param each được gọi mỗi lần đọc một đỉnh, kể cả đỉnh đọc lên mới thấy không khớp */
    Stream<Vertex> vertices(Search search, Runnable each);

    Stream<Edge> edges(Search search);

    /** @param each được gọi mỗi lần đọc một cạnh, kể cả cạnh đọc lên mới thấy không khớp */
    Stream<Edge> edges(Search search, Runnable each);

    /**
     * Chia việc tìm đỉnh thành nhiều khúc để nhiều luồng cùng đọc. Ít dữ liệu quá thì chỉ có một khúc.
     *
     * @param most cần nhiều nhất chừng này khúc
     */
    List<ResultPart<Vertex>> vertexParts(Search search, int most);

    /** Như {@link #vertexParts}, với cạnh. */
    List<ResultPart<Edge>> edgeParts(Search search, int most);

    /**
     * Chia những cạnh của một đỉnh, dành cho đỉnh có rất nhiều cạnh. Thứ tự như của
     * {@link #edges(Object, Direction, List)}.
     *
     * @param direction một chiều, không được là BOTH
     * @param after chỉ lấy những cạnh đứng sau cạnh này của đỉnh; null là lấy hết
     */
    List<ResultPart<Edge>> edgeParts(Object vertex, Direction direction, List<String> labels, EdgeId after, int most);

    /**
     * Một phần của kết quả tìm kiếm, để đi hết một kết quả lớn qua nhiều lần đọc.
     *
     * @param after {@link ResultSlice#next} của lần trước, null là đọc từ đầu
     * @param each được gọi mỗi lần đọc một dòng
     */
    ResultSlice<Vertex> vertices(Search search, String after, long limit, Runnable each);

    /** ID người dùng đưa vào, đổi về đúng kiểu mà loại đỉnh này dùng. */
    Object vertexId(String label, Object id);

    /** ID tính từ giá trị các khóa chính, hoặc chính là giá trị đầu tiên nếu loại này do người dùng đặt ID. */
    Object vertexId(String label, List<?> keys);

    /**
     * Một đoạn đỉnh hoặc cạnh của một loại, để đọc hết loại đó mà không phải giữ một ảnh chụp suốt cả buổi.
     *
     * @param after ID của thứ cuối cùng đã đọc, viết thành chữ; null là đọc từ đầu
     * @param last ID cuối cùng cần đọc; null là đọc tới hết
     */
    List<Element> slice(Label label, String after, String last, int limit);

    /** Ghi chú đã lưu cùng dữ liệu bằng {@link GraphWriteSession#note}, hoặc null. */
    String note(String name);

    /** Đỉnh hoặc cạnh này có thỏa mọi điều kiện không. */
    boolean matches(Element element, List<Condition> conditions);

    /**
     * Đếm đỉnh hoặc cạnh của một loại mà không đọc nội dung, trừ khi có thứ đã hết hạn cần bỏ ra. Việc đếm được chia
     * thành nhiều khúc, cộng kết quả của các khúc lại là xong. Mỗi khúc nhận một việc để gọi ở mỗi dòng, nhờ đó bên gọi
     * dừng được khi đếm quá lâu.
     *
     * @param most cần nhiều nhất chừng này khúc
     */
    List<ToLongFunction<Runnable>> countParts(Label label, int most);

    /** Ước lượng việc tìm đỉnh hoặc cạnh của một loại theo những điều kiện này. Gần như tức thì, không đọc nội dung. */
    SearchEstimate estimate(Label label, List<Condition> conditions);
}
