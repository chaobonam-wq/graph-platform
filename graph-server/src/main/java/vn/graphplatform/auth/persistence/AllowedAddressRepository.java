package vn.graphplatform.auth.persistence;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.auth.domain.AllowedAddress;

/** Các địa chỉ máy được phép gọi vào, khi hệ thống bật danh sách này. */
public interface AllowedAddressRepository extends ListCrudRepository<AllowedAddress, Long> {
    List<AllowedAddress> findAllByOrderById();

    boolean existsByAddress(String address);
}
