package vn.graphplatform.auth.domain;

import java.util.Set;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một tài khoản có mặt trong một không gian.
 *
 * @param admin quản trị không gian: làm được mọi việc với mọi đồ thị trong đó, và giao quyền cho người khác
 */
@Table
public record Member(
        @Id Long id,
        String space,
        long accountId,
        boolean admin,
        @MappedCollection(idColumn = "member_id") Set<MemberRole> roles) {
    /** Một vai trò mà thành viên này được giao. */
    public record MemberRole(long roleId) {}
}
