package vn.graphplatform.schema.persistence;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** Mỗi thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị là một dòng. */
public interface SchemaRowRepository extends ListCrudRepository<SchemaRow, Long> {
    List<SchemaRow> findByGraphIdOrderById(long graphId);

    @Modifying
    @Query("delete from schema_element where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
