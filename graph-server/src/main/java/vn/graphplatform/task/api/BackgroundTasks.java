package vn.graphplatform.task.api;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.task.model.Task;
import vn.graphplatform.task.model.Task.Status;

/** Gửi việc chạy ở nền, theo dõi và hủy. */
public interface BackgroundTasks {
    /** Thêm tác vụ người dùng gửi. Họ hủy và xóa được. */
    Task submit(Graph graph, String type, String name, Object input);

    /** Thêm tác vụ mà dữ liệu cần có để đúng, ví dụ dựng chỉ mục. Người dùng không hủy được. */
    Task submitSystem(Graph graph, String type, String name, Object input);

    Task get(Graph graph, long id);

    /** Vài tác vụ của đồ thị này. Tác vụ không còn, hoặc không được xem, thì không có trong kết quả. */
    List<Task> some(Graph graph, List<Long> ids);

    /**
     * Các tác vụ, mới đứng trước, không kèm dữ liệu vào và kết quả. Tìm theo một phần tên, hoặc theo số hiệu viết là
     * #12.
     */
    Page<Task> page(Graph graph, String type, String status, String search, Paging paging);

    /** Đồ thị còn tác vụ hệ thống chưa xong không. */
    boolean busy(Graph graph);

    /** Tác vụ gửi gần đây nhất của một loại, hoặc rỗng nếu chưa có. */
    Optional<Task> last(Graph graph, String type);

    /** Mọi tác vụ chưa xong của cả máy chủ, việc đang chạy đứng trước. Dành cho quản trị hệ thống. */
    List<Task> unfinished();

    /**
     * Những tác vụ hỏng của cả máy chủ từ {@code since} tới giờ, mới đứng trước, kèm lý do. Dành cho quản trị hệ thống.
     */
    List<Task> failed(LocalDateTime since);

    /** Số tác vụ của cả máy chủ theo trạng thái, tính những tác vụ đổi trạng thái sau {@code since}. */
    Map<Status, Long> count(LocalDateTime since);

    void cancel(Graph graph, long id);

    void delete(Graph graph, List<Long> ids);
}
