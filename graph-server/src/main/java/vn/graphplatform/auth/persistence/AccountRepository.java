package vn.graphplatform.auth.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.Account;
import vn.graphplatform.web.api.RequestCache;

/** Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng. */
public interface AccountRepository extends ListCrudRepository<Account, Long> {
    Optional<Account> findByUsername(String username);

    /** Để xét quyền: trong một yêu cầu thì chỉ hỏi SQL một lần. Sắp sửa tài khoản thì phải dùng {@link #hold}. */
    default Optional<Account> asked(String username) {
        return RequestCache.get("account " + username, () -> findByUsername(username));
    }

    List<Account> findAllByOrderByUsername();

    /**
     * Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất, để hai người cùng sửa thì không ai ghi đè mất phần của
     * người kia.
     */
    @Query("select * from account where username = :username for update")
    Optional<Account> hold(String username);

    @Query("select count(*) > 0 from account where lower(username) = lower(:username)")
    boolean taken(String username);

    /**
     * Những quản trị hệ thống còn dùng được, giữ các dòng đó đến hết giao dịch để hai người không cùng lúc hạ cấp nhau.
     */
    @Query("select id from account where super_admin and not disabled for update")
    List<Long> lockSuperAdmins();
}
