package vn.graphplatform.auth.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.Member;

/** Ai là thành viên của không gian nào, và được giao những vai trò gì. */
public interface MemberRepository extends ListCrudRepository<Member, Long> {
    List<Member> findBySpace(String space);

    List<Member> findByAccountId(long accountId);

    /** Chỉ biết ai ở không gian nào, không đọc vai trò, nên hỏi cho cả trang tài khoản cũng chỉ là một câu SQL. */
    record Seat(long accountId, String space, boolean admin) {}

    @Query("select account_id, space, admin from member where account_id in (:accounts) order by space")
    List<Seat> seats(Collection<Long> accounts);

    Optional<Member> findBySpaceAndAccountId(String space, long accountId);

    @Modifying
    @Query("delete from member where space = :space")
    void deleteBySpace(String space);
}
