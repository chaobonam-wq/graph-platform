package vn.graphplatform.schema.persistence;

import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.schema.domain.SchemaCounter;

/** Bộ đếm để cấp số cho các loại và thuộc tính. Khóa của đỉnh và cạnh dùng số này thay cho tên. */
public interface SchemaCounterRepository extends ListCrudRepository<SchemaCounter, Long> {}
