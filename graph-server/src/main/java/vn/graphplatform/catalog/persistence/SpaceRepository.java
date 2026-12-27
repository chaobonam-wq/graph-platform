package vn.graphplatform.catalog.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.catalog.domain.Space;

/** Các không gian đồ thị. */
public interface SpaceRepository extends ListCrudRepository<Space, Long> {
    Optional<Space> findByName(String name);

    List<Space> findAllByOrderById();

    /** Đọc và giữ dòng này đến hết giao dịch, để hai người cùng tạo đồ thị không vượt được giới hạn. */
    @Query("select * from space where name = :name for update")
    Optional<Space> lock(String name);
}
