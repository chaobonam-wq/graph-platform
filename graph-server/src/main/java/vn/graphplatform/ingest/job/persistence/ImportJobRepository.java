package vn.graphplatform.ingest.job.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ingest.job.domain.ImportJob;

/** Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần. */
public interface ImportJobRepository extends ListCrudRepository<ImportJob, Long> {
    List<ImportJob> findByGraphIdOrderByIdDesc(long graphId);

    Optional<ImportJob> findByGraphIdAndName(long graphId, String name);

    List<ImportJob> findByScheduleAndEnabled(ImportJob.Schedule schedule, boolean enabled);

    List<ImportJob> findByEnabledTrueAndNextAtLessThanEqual(LocalDateTime now);

    /**
     * Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. Từ đây về sau chỉ được dùng bản này, bản đọc trước đó có
     * thể đã cũ.
     */
    @Query("select * from import_job where id = :id for update")
    Optional<ImportJob> hold(long id);

    @Query("select * from import_job where creator = :username order by id for update")
    List<ImportJob> holdOf(String username);

    @Modifying
    @Query("update import_job set next_at = :next where id = :id")
    void next(long id, LocalDateTime next);

    @Modifying
    @Query("update import_job set enabled = :enabled where id = :id")
    void enable(long id, boolean enabled);

    /** Lịch chạy với quyền của người này nên không chạy được nữa. */
    @Modifying
    @Query("update import_job set creator = '(đã xóa)', enabled = false where creator = :username")
    void forget(String username);

    @Modifying
    @Query("delete from import_job where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
