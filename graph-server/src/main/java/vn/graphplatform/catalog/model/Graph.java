package vn.graphplatform.catalog.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param store tên thư mục RocksDB đang chứa đỉnh và cạnh
 * @param version tăng mỗi lần đổi schema hoặc đổi kho, để biết bản đang nhớ còn đúng không
 * @param readOlap có hiện kết quả thuật toán trên đỉnh không
 * @param changes có gửi mỗi lần đổi đỉnh, cạnh cho hệ thống khác không
 */
@Table
public record Graph(
        @Id Long id,
        String space,
        String name,
        String nickname,
        String store,
        long version,
        boolean isDefault,
        boolean readOlap,
        Changes changes,
        String creator,
        LocalDateTime createdAt) {
    /** IDS: chỉ báo đỉnh, cạnh nào đổi. FULL: kèm thuộc tính. */
    public enum Changes {
        OFF,
        IDS,
        FULL
    }

    public Graph withNickname(String nickname) {
        return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
    }

    public Graph withStore(String store) {
        return new Graph(
                id, space, name, nickname, store, version + 1, isDefault, readOlap, changes, creator, createdAt);
    }

    public Graph withReadOlap(boolean readOlap) {
        return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
    }

    public Graph withChanges(Changes changes) {
        return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
    }

    public Graph withDefault(boolean isDefault) {
        return new Graph(id, space, name, nickname, store, version, isDefault, readOlap, changes, creator, createdAt);
    }
}
