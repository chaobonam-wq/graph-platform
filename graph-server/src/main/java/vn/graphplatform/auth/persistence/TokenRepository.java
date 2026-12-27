package vn.graphplatform.auth.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.ApiToken;

/** Các mã truy cập cho chương trình khác gọi vào. Chỉ lưu bản băm nên không đọc lại được mã. */
public interface TokenRepository extends ListCrudRepository<ApiToken, Long> {
    Optional<ApiToken> findByHash(String hash);

    List<ApiToken> findByAccountIdOrderByIdDesc(long accountId);

    @Modifying
    @Query("update api_token set last_used = :now where id = :id")
    void used(long id, LocalDateTime now);
}
