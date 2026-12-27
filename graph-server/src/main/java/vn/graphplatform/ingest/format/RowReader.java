package vn.graphplatform.ingest.format;

import java.util.List;

/** Đang đọc một nguồn. Chỉ một luồng dùng. */
public interface RowReader extends AutoCloseable {
    /** Tên các cột, hoặc null nếu mỗi dòng có thể có những cột khác nhau. */
    List<String> columns();

    /** Dòng kế tiếp. Trả về null là hết, hoặc là tạm thời chưa có tin mới nếu đang theo dõi một nguồn chạy liên tục. */
    SourceRow next();

    /**
     * Chỗ ngay sau dòng vừa trả về. Mở lại nguồn với chữ này thì đọc tiếp được từ đó. Null là nguồn này không đánh dấu
     * được chỗ đang đọc.
     */
    String position();

    /** Đã đọc được khoảng bao nhiêu phần trăm, hoặc -1 nếu không biết. */
    default int percent() {
        return -1;
    }

    /** Mọi dòng đã trả về đều đã được ghi xong. */
    default void written() {}

    @Override
    void close();
}
