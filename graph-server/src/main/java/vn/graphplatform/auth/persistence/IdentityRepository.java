package vn.graphplatform.auth.persistence;

import java.util.Optional;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.Identity;

/** Tài khoản nào ở đây ứng với người nào trên máy chủ danh tính của công ty. */
public interface IdentityRepository extends ListCrudRepository<Identity, Long> {
    Optional<Identity> findByAccountId(long accountId);

    Optional<Identity> findByIssuerAndSubject(String issuer, String subject);
}
