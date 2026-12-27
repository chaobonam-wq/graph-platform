package vn.graphplatform.execution.api;

import java.util.function.Function;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.execution.session.LimitedGraphSession;

/** Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả. */
public interface ExecutionService {
    /** Câu báo lỗi khi một việc chỉ được đọc lại định ghi. */
    String READ_ONLY = "Ở đây chỉ được đọc, không được sửa dữ liệu";

    /** Bên gọi muốn biết hoặc can thiệp vào những lúc nào khi câu đang chạy. */
    interface Watcher {
        Watcher NONE = new Watcher() {};

        /** Gọi đều đặn; ném lỗi ra thì câu dừng. */
        default void alive() {}

        /**
         * Có phải dừng không. Được hỏi từ luồng khác, mỗi giây một lần, để dừng cả khi câu đang kẹt trong một vòng lặp
         * của thư viện.
         */
        default boolean stopping() {
            return false;
        }

        /** Sắp mở giao dịch ghi. */
        default void writing() {}

        /** Giao dịch ghi đã bị hủy, không có gì được ghi. */
        default void undone() {}
    }

    /**
     * Chạy ngay và chờ kết quả.
     *
     * @param content nội dung câu, để quản trị biết cái gì đang chạy
     */
    <T> T runNow(Graph graph, String content, Function<LimitedGraphSession, T> work);

    /** Như {@link #runNow}, nhưng việc nào định ghi thì báo lỗi, không có gì được ghi. */
    <T> T readNow(Graph graph, String content, Function<LimitedGraphSession, T> work);

    /** Chạy ngay trên luồng này, với mức dùng của tác vụ nền. */
    <T> T runInTask(Graph graph, String content, Function<LimitedGraphSession, T> work, Watcher watcher);

    /**
     * Đọc trên một ảnh chụp mà không giới hạn thời gian và số lần đọc, dành cho việc nền phải xem cả đồ thị.
     *
     * @param alive được gọi đều đặn; ném lỗi ra thì việc dừng
     */
    <T> T readAll(Graph graph, Function<LimitedGraphSession, T> work, Runnable alive);
}
