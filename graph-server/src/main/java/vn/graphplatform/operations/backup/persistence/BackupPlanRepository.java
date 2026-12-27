package vn.graphplatform.operations.backup.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.operations.backup.domain.BackupPlan;

/** Lịch sao lưu tự động của từng đồ thị. */
public interface BackupPlanRepository extends ListCrudRepository<BackupPlan, Long> {
    Optional<BackupPlan> findByGraphId(long graphId);

    List<BackupPlan> findByNextAtLessThanEqual(LocalDateTime now);

    /** Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. */
    @Query("select * from backup_plan where id = :id for update")
    Optional<BackupPlan> hold(long id);

    @Modifying
    @Query("update backup_plan set next_at = :next where id = :id")
    void next(long id, LocalDateTime next);

    @Modifying
    @Query("delete from backup_plan where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
