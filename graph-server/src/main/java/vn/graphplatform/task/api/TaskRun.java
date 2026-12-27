package vn.graphplatform.task.api;

/** Một lần chạy của tác vụ, đưa cho {@link TaskHandler}. */
public interface TaskRun {
    /** Số hiệu của tác vụ. */
    long id();

    long graphId();

    /** Dữ liệu vào, như lúc gửi. */
    <T> T input(Class<T> type);

    /**
     * Báo đã làm được bao nhiêu phần trăm. Gọi thường xuyên được, vì đây cũng là chỗ việc dừng lại khi bị hủy hoặc khi
     * ứng dụng đang tắt.
     */
    void progress(int percent);

    /**
     * Có phải dừng không, vì bị hủy hoặc vì ứng dụng đang tắt. Gọi được từ luồng khác, dành cho việc có vòng lặp nằm
     * trong thư viện nên không gọi {@link #progress} được.
     */
    boolean stopping();
}
