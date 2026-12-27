package vn.graphplatform.schema.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.schema.domain.SchemaTemplate;

/** Các mẫu schema mà người dùng lưu lại để dùng cho đồ thị khác. */
public interface SchemaTemplateRepository extends ListCrudRepository<SchemaTemplate, Long> {
    Optional<SchemaTemplate> findBySpaceAndName(String space, String name);

    List<SchemaTemplate> findBySpaceOrderByName(String space);

    @Modifying
    @Query("delete from schema_template where space = :space")
    void deleteBySpace(String space);
}
