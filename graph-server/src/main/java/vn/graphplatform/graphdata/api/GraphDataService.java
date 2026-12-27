package vn.graphplatform.graphdata.api;

import java.util.function.Function;
import vn.graphplatform.catalog.model.Graph;

/** Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi. */
public interface GraphDataService {
    /** Đọc trên một ảnh chụp: từ đầu đến cuối {@code work} chỉ thấy dữ liệu của cùng một thời điểm. */
    <T> T read(Graph graph, Function<GraphReadSession, T> work);

    /**
     * Ghi trong một giao dịch: được hết hoặc không được gì. {@code work} có thể được chạy lại từ đầu khi đụng người
     * khác, nên nó không được sửa gì bên ngoài đồ thị.
     */
    <T> T write(Graph graph, Function<GraphWriteSession, T> work);

    /**
     * Xóa đỉnh cùng mọi cạnh của nó. Đỉnh có quá nhiều cạnh thì xóa cạnh theo đợt trước, mỗi đợt một giao dịch, nên
     * giữa chừng có thể thấy đỉnh còn mà một phần cạnh đã mất.
     */
    boolean removeVertex(Graph graph, Object id);
}
