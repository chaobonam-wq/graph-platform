package vn.graphplatform.task.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.task.model.Task;

/** Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng. */
public interface TaskRepository extends ListCrudRepository<Task, Long> {
    String COLUMNS = "id, graph_id, type, name, status, progress, null as input, null as result, system, creator, "
            + "created_at, updated_at, attempts";

    @Query("select * from task where status = 'NEW' order by id limit 1000")
    List<Task> waiting();

    String MATCHING = """
             from task
            where graph_id = :#{#wanted.graphId()}
              and (:#{#wanted.creator()} = '' or creator = :#{#wanted.creator()})
              and (:#{#wanted.type()} = '' or type = :#{#wanted.type()})
              and (:#{#wanted.status()} = '' or status = :#{#wanted.status()})
              and (lower(name) like :#{#wanted.name()} or name in (:#{#wanted.names()}) or id = :#{#wanted.id()})
            """;

    /** Không kèm dữ liệu vào và kết quả, vì có thể rất lớn. */
    @Query("select " + COLUMNS + MATCHING + "order by id desc limit :size offset :offset")
    List<Task> page(TaskFilter wanted, long size, long offset);

    @Query("select count(*)" + MATCHING)
    long count(TaskFilter wanted);

    @Query("select count(*) from task where graph_id = :graphId and system and status in ('NEW', 'RUNNING')")
    long unfinishedSystem(long graphId);

    @Query("select " + COLUMNS + " from task where status in ('NEW', 'RUNNING') order by status desc, id limit 1000")
    List<Task> unfinished();

    /** Kết quả của tác vụ hỏng là câu báo lỗi, nên không lớn. */
    @Query("""
            select id, graph_id, type, name, status, progress, null as input, result, system, creator,
              created_at, updated_at, attempts
            from task
            where status = 'FAILED'
              and updated_at > :since
            order by updated_at desc limit 200
            """)
    List<Task> failed(LocalDateTime since);

    Optional<Task> findFirstByGraphIdAndTypeOrderByIdDesc(long graphId, String type);

    long countByStatusAndUpdatedAtAfter(Task.Status status, LocalDateTime since);

    @Modifying
    @Query("""
            update task
            set status = 'RUNNING', updated_at = :now, attempts = attempts + 1
            where id = :id
              and status = 'NEW'
            """)
    int start(long id, LocalDateTime now);

    @Query("select count(*) > 0 from task where id = :id and status = 'RUNNING'")
    boolean running(long id);

    @Modifying
    @Query("update task set progress = :progress, updated_at = :now where id = :id and status = 'RUNNING'")
    int progress(long id, int progress, LocalDateTime now);

    @Modifying
    @Query("""
            update task
            set status = :status, progress = :progress, result = :result, updated_at = :now
            where id = :id
              and status = 'RUNNING'
            """)
    int finish(long id, Task.Status status, int progress, String result, LocalDateTime now);

    @Modifying
    @Query("update task set status = 'CANCELLED', updated_at = :now where id = :id and status in ('NEW', 'RUNNING')")
    int cancel(long id, LocalDateTime now);

    /** Việc dừng lại vì ứng dụng tắt đúng cách, nên lần này không tính. */
    @Modifying
    @Query("""
            update task
            set status = 'NEW', progress = 0, attempts = attempts - 1
            where id = :id
              and status = 'RUNNING'
            """)
    int giveBack(long id);

    /** Những việc đang dở khi ứng dụng tắt đột ngột thì quay lại hàng đợi. */
    @Modifying
    @Query("update task set status = 'NEW', progress = 0 where status = 'RUNNING'")
    int requeue();

    @Modifying
    @Query("update task set creator = '(đã xóa)' where creator = :username")
    void forget(String username);

    @Modifying
    @Query("delete from task where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
