package vn.graphplatform.graphdata.api;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;

/** Những thay đổi của đồ thị đang chờ báo cho hệ thống khác. */
public interface GraphChangeReader {
    /** CLEARED, RESTORED: cả đồ thị bị xóa trắng, bị thay bằng bản sao lưu. Mọi thứ báo trước đó không còn đúng nữa. */
    enum Action {
        CREATED,
        UPDATED,
        DELETED,
        CLEARED,
        RESTORED;

        public boolean whole() {
            return this == CLEARED || this == RESTORED;
        }
    }

    /**
     * @param kind {@code vertex}, {@code edge} hoặc {@code graph}
     * @param data nội dung sau khi đổi; đã xóa thì chỉ có ID, loại và hai đầu
     */
    record Change(String kind, Action action, String id, Map<String, Object> data) {}

    /** Một dòng của bảng chờ. */
    record Row(byte[] key, long time, List<Change> changes) {
        /** Số của dòng này, không trùng với dòng nào khác của đồ thị. */
        public long number() {
            return ByteBuffer.wrap(key).getLong();
        }
    }

    /** Từ lúc hàm này trả về, mọi lần ghi đều theo cách mới. Tắt đi thì những gì chưa gửi bị bỏ. */
    void change(Graph graph, Changes changes);

    /** Những dòng cũ nhất, đủ {@code most} thay đổi thì thôi. */
    List<Row> first(Graph graph, int most);

    /** Những dòng này đã gửi xong. */
    void sent(Graph graph, List<Row> rows);

    /** Số thay đổi chưa gửi. */
    long waiting(Graph graph);
}
