package vn.graphplatform.graphdata.index;

import static vn.graphplatform.shared.error.DomainException.conflict;

import java.util.Arrays;
import java.util.stream.Stream;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.bytes.ByteReader;
import vn.graphplatform.store.model.Table;
import vn.graphplatform.store.session.StoreTransaction;

/** Giữ luật của chỉ mục UNIQUE: mỗi giá trị chỉ có một chủ. */
public final class UniqueConstraintChecker {
    /** Chủ đang ghi trong chỉ mục có thể đã hết hạn mà chưa ai dọn, khi đó giá trị này dùng lại được. */
    @FunctionalInterface
    public interface DeadOwners {
        /** Dọn chủ ở khóa này nếu nó không còn. Trả về false nếu nó vẫn còn. */
        boolean remove(boolean edge, byte[] key);
    }

    private final StoreTransaction tx;
    private final Schema schema;
    private final DeadOwners dead;

    public UniqueConstraintChecker(StoreTransaction tx, Schema schema, DeadOwners dead) {
        this.tx = tx;
        this.schema = schema;
        this.dead = dead;
    }

    /** Báo lỗi nếu giá trị này đang thuộc về đỉnh hoặc cạnh khác. */
    void check(byte[] key, byte[] owner) {
        byte[] current = tx.lock(Table.INDEX, key);
        if (current == null || Arrays.equals(current, owner)) {
            return;
        }
        long id = new ByteReader(key).number();
        Label label = Stream.<Label>concat(schema.vertexLabels().stream(), schema.edgeLabels().stream())
                .filter(l -> l.index(id).isPresent())
                .findFirst()
                .orElseThrow();
        if (dead.remove(label instanceof EdgeLabel, current)) {
            return;
        }
        throw conflict(
                "Đã có '%s' khác mang cùng %s",
                label.name(), String.join(", ", label.index(id).orElseThrow().fields()));
    }

    boolean owns(byte[] key, byte[] owner) {
        return Arrays.equals(tx.lock(Table.INDEX, key), owner);
    }
}
