package vn.graphplatform.catalog.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.catalog.model.Graph;

/** Các đồ thị đang có. Bảng này chỉ ghi thông tin về đồ thị, còn đỉnh và cạnh nằm trong kho RocksDB. */
public interface GraphRepository extends ListCrudRepository<Graph, Long> {
    Optional<Graph> findBySpaceAndName(String space, String name);

    List<Graph> findBySpaceOrderByName(String space);

    int countBySpace(String space);

    List<Graph> findByChangesNot(Graph.Changes changes);

    /** Tăng phiên bản, đồng thời giữ dòng này đến hết giao dịch: ai muốn đổi cùng đồ thị thì phải chờ. */
    @Modifying
    @Query("update graph set version = version + 1 where id = :id")
    int nextVersion(long id);
}
