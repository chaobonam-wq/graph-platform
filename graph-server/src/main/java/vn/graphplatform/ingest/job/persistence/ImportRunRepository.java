package vn.graphplatform.ingest.job.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ingest.job.domain.ImportRun;

/**
 * Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong. Dừng rồi chạy
 * tiếp thì lần chạy được giao cho tác vụ khác, và tác vụ cũ còn sót lại không đổi được gì nữa: {@code task} phải đúng
 * là tác vụ đang giữ nó, 0 nếu là việc chạy suốt.
 */
public interface ImportRunRepository extends ListCrudRepository<ImportRun, Long> {
    List<ImportRun> findByJobIdOrderByIdDesc(long jobId);

    Optional<ImportRun> findFirstByJobIdOrderByIdDesc(long jobId);

    /** Lần chạy chưa xong của việc này. */
    default Optional<ImportRun> active(long jobId) {
        return findFirstByJobIdOrderByIdDesc(jobId).filter(run -> !run.status().finished());
    }

    @Query("""
            select r.*
            from import_run r
            join (select max(id) as id from import_run group by job_id) latest on latest.id = r.id
            join import_job j on j.id = r.job_id
            where j.graph_id = :graphId
            """)
    List<ImportRun> latest(long graphId);

    @Query("select r.id from import_run r join import_job j on j.id = r.job_id where j.graph_id = :graphId")
    List<Long> idsByGraph(long graphId);

    @Modifying
    @Query("""
            update import_run
            set status = 'WAITING', task_id = :taskId, message = null, creator = :creator, updated_at = :now
            where id = :id
            """)
    void again(long id, Long taskId, String creator, LocalDateTime now);

    @Modifying
    @Query("""
            update import_run
            set status = 'RUNNING', updated_at = :now
            where id = :id
              and coalesce(task_id, 0) = :task
              and status in ('WAITING', 'RUNNING')
            """)
    int running(long id, long task, LocalDateTime now);

    /** Số đếm thì lúc nào cũng ghi, vì đợt cuối có thể xong ngay sau khi có người bấm dừng. */
    @Modifying
    @Query("""
            update import_run
            set rows_read = :read, rows_failed = :failed, vertices = :vertices, edges = :edges,
              progress = :progress, updated_at = :now
            where id = :id
              and coalesce(task_id, 0) = :task
            """)
    void count(long id, long task, long read, long failed, long vertices, long edges, int progress, LocalDateTime now);

    @Modifying
    @Query("update import_run set message = :message, updated_at = :now where id = :id")
    void say(long id, String message, LocalDateTime now);

    @Modifying
    @Query("""
            update import_run
            set status = :status, message = :message, updated_at = :now
            where id = :id
              and coalesce(task_id, 0) = :task
              and status in ('WAITING', 'RUNNING')
            """)
    int finish(long id, long task, ImportRun.Status status, String message, LocalDateTime now);

    @Modifying
    @Query("""
            update import_run
            set status = 'STOPPED', updated_at = :now
            where task_id = :taskId
              and status in ('WAITING', 'RUNNING')
            """)
    void stopByTask(long taskId, LocalDateTime now);
}
