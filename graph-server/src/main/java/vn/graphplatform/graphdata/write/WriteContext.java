package vn.graphplatform.graphdata.write;

import java.util.Map;
import vn.graphplatform.graphdata.outbox.ChangeRecorder;
import vn.graphplatform.graphdata.read.ReadContext;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.store.session.StoreTransaction;

/** Những gì mọi phần của một giao dịch ghi dùng chung. */
public record WriteContext(
        StoreTransaction tx,
        ReadContext read,
        ElementLocks locks,
        WritePermissions permissions,
        PropertyValidator properties,
        PropertyMerger merger,
        EndpointValidator ends,
        ExpirationPolicy expiration,
        ElementRowWriter rows) {
    /**
     * Thuộc tính đầy đủ của một đỉnh hoặc cạnh mới.
     *
     * @param label loại này theo những gì người ghi được xem
     * @param whole loại này với đủ mọi thuộc tính, là chính {@code label} nếu không bị giấu gì
     */
    Map<String, Object> fresh(Label label, Label whole, Map<String, Object> written) {
        if (whole == label) {
            return written;
        }
        permissions.create(whole, read.full().defaults(whole));
        return properties.combine(whole, written, Map.of());
    }

    /** @param recorder null là không ai cần biết đồ thị này đổi gì */
    public static WriteContext of(StoreTransaction tx, ReadContext read, ChangeRecorder recorder) {
        ElementLocks locks = new ElementLocks(tx, read.full());
        WritePermissions permissions = new WritePermissions(read);
        PropertyValidator properties = new PropertyValidator(read.full());
        EndpointValidator ends = new EndpointValidator(tx, read);
        return new WriteContext(
                tx,
                read,
                locks,
                permissions,
                properties,
                new PropertyMerger(read.full(), read.schema(), properties),
                ends,
                new ExpirationPolicy(read.visibility().now()),
                new ElementRowWriter(tx, read, locks, permissions, properties, ends, recorder));
    }
}
