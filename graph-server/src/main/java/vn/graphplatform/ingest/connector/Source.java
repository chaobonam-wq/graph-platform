package vn.graphplatform.ingest.connector;

import vn.graphplatform.ingest.format.RowReader;

/**
 * Cách đọc một loại nguồn dữ liệu. Thêm một loại nguồn là thêm một lớp thực hiện interface này.
 *
 * @param <C> cấu hình của loại nguồn này, không gồm mật khẩu
 */
public interface Source<C> {
    /** Dữ liệu lấy từ đâu. */
    enum Type {
        FILE,
        HDFS,
        DATABASE,
        KAFKA,
        GRAPH
    }

    /**
     * Đọc phần nào của nguồn.
     *
     * @param from chỗ đã đọc tới ở lần trước, null là đọc từ đầu
     * @param to chỗ phải dừng, null là đọc tới hết
     * @param live đọc hết rồi thì chờ dữ liệu mới
     * @param reader tên của việc đang đọc, để máy chủ nguồn biết ai đang nối tới
     */
    record Part(String from, String to, boolean live, String reader) {
        public static Part all(String reader) {
            return new Part(null, null, false, reader);
        }
    }

    Type type();

    Class<C> config();

    /** Báo lỗi nếu cấu hình thiếu, sai, hoặc người hiện tại không được dùng nguồn này. Chưa nối tới nguồn. */
    void validate(String space, C config);

    /** Mật khẩu của nguồn được gửi tới đâu, với tên nào. Null là loại nguồn này không có mật khẩu. */
    default String target(C config) {
        return null;
    }

    /** Nối tới nguồn. Báo lỗi nếu không nối được. */
    RowReader open(String space, C config, String password, Part part);
}
