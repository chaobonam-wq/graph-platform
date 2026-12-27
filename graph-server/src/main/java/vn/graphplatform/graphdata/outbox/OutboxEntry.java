package vn.graphplatform.graphdata.outbox;

import java.nio.ByteBuffer;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.graphdata.api.GraphChangeReader.Change;
import vn.graphplatform.graphdata.model.Ids;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/**
 * Một dòng của bảng CHANGE: những thay đổi của một giao dịch, đang chờ báo ra ngoài.
 *
 * @param time lúc giao dịch được ghi
 */
public record OutboxEntry(long time, List<Change> changes) {
    /** Giao dịch lớn thì chia ra, để người gửi không phải đọc một dòng quá dài. */
    private static final int MOST_IN_ROW = 1000;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static void keep(StoreTransaction tx, List<Change> changes) {
        for (int from = 0; from < changes.size(); from += MOST_IN_ROW) {
            List<Change> some = changes.subList(from, Math.min(changes.size(), from + MOST_IN_ROW));
            // Kèm số thay đổi trong khóa, để đếm được mà không phải đọc nội dung.
            byte[] key = ByteBuffer.allocate(Long.BYTES + Integer.BYTES)
                    .putLong(Ids.next())
                    .putInt(some.size())
                    .array();
            tx.put(Table.CHANGE, key, JSON.writeValueAsBytes(new OutboxEntry(System.currentTimeMillis(), some)));
        }
    }

    static OutboxEntry read(byte[] value) {
        return JSON.readValue(value, OutboxEntry.class);
    }

    /** Dòng này có bao nhiêu thay đổi. */
    static int count(byte[] key) {
        return ByteBuffer.wrap(key).getInt(Long.BYTES);
    }
}
