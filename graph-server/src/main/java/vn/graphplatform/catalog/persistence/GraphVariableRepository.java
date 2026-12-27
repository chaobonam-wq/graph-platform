package vn.graphplatform.catalog.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.catalog.domain.GraphVariable;

/** Các biến có tên mà người dùng lưu kèm một đồ thị. */
public interface GraphVariableRepository extends ListCrudRepository<GraphVariable, Long> {
    List<GraphVariable> findByGraphIdOrderByName(long graphId);

    Optional<GraphVariable> findByGraphIdAndName(long graphId, String name);

    int countByGraphId(long graphId);

    @Modifying
    @Query("delete from graph_variable where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
