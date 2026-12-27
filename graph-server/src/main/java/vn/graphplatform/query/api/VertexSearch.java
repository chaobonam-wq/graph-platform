package vn.graphplatform.query.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn. Không phân biệt hoa thường và dấu: "nguyen an" ra cả "Nguyễn Văn
 * An".
 */
public interface VertexSearch {
    /**
     * @param vertices khớp nhất đứng trước
     * @param complete false nếu đồ thị quá lớn mà không có chỉ mục giúp được, nên có thể còn sót
     */
    record Found(List<Vertex> vertices, boolean complete) {}

    /**
     * Một đỉnh được gọi đúng tên.
     *
     * @param property thuộc tính giữ tên đó, null nếu tên đó là ID của đỉnh
     */
    record Named(Vertex vertex, String property) {
        /** Tên, viết như trong dữ liệu. */
        public String name() {
            return String.valueOf(
                    property == null ? vertex.id() : vertex.properties().get(property));
        }
    }

    /** Những đỉnh có tên như vậy. Nhiều tên thì mỗi tên được một phần đều nhau. */
    Found named(LimitedGraphSession view, Collection<String> names, int limit);

    /**
     * Tìm trong lúc người dùng còn đang gõ, nên từ cuối có thể mới gõ được một nửa.
     *
     * @param label chỉ tìm trong loại đỉnh này, null là mọi loại
     */
    Found typed(LimitedGraphSession view, String text, String label, int limit);

    /**
     * Những đỉnh mang đúng tên hoặc đúng mã đó, chỉ bỏ qua chuyện hoa thường: "Hùng" và "Hưng" là hai người khác nhau.
     *
     * @param label loại đỉnh có {@link VertexLabel#nameField}
     * @return tên → các đỉnh. Tên nào không có đỉnh nào thì vắng mặt
     */
    Map<String, List<Vertex>> called(LimitedGraphSession view, VertexLabel label, Collection<String> names);

    /**
     * Trong những cụm từ này, cụm nào là trọn tên hoặc mã của một đỉnh, thuộc loại nào cũng được. Gõ có dấu thì phải
     * đúng dấu, gõ không dấu thì dấu nào cũng được.
     *
     * @return cụm từ → các đỉnh. Cụm không phải tên của đỉnh nào thì vắng mặt
     */
    Map<String, List<Named>> mentioned(LimitedGraphSession view, Collection<String> phrases);
}
