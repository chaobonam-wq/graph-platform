package vn.graphplatform.query.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.query.api.QueryStatistics.Usage;
import vn.graphplatform.query.domain.QueryHistory;
import vn.graphplatform.query.model.Language;

/** Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê. */
public interface QueryHistoryRepository extends ListCrudRepository<QueryHistory, Long> {
    @Query("""
            select *
            from query_history
            where graph_id = :graphId
              and username = :username
              and language = :language
            order by id desc limit :size offset :offset
            """)
    List<QueryHistory> page(long graphId, String username, Language language, long size, long offset);

    long countByGraphIdAndUsernameAndLanguage(long graphId, String username, Language language);

    @Modifying
    @Query("update query_history set status = :status where id = :id")
    void mark(long id, QueryHistory.Status status);

    @Modifying
    @Query("""
            update query_history
            set status = :status, duration = :duration, reads = :reads, error = :error
            where id = :id
            """)
    void finish(long id, QueryHistory.Status status, long duration, long reads, String error);

    /** Gộp các lần chạy có chung dạng câu. Nguyên văn lấy từ lần chạy lâu nhất, nên mỗi nhóm chỉ đọc một nội dung. */
    @Query("""
            select graph_id, language, shape, content as sample,
              times, average, longest, total, reads, failed, last_run
            from (
              select graph_id, language, shape, content,
                row_number() over (partition by graph_id, language, shape order by duration desc, id desc) as place,
                count(*) over (partition by graph_id, language, shape) as times,
                cast(avg(duration) over (partition by graph_id, language, shape) as bigint) as average,
                max(duration) over (partition by graph_id, language, shape) as longest,
                cast(sum(duration) over (partition by graph_id, language, shape) as bigint) as total,
                max(reads) over (partition by graph_id, language, shape) as reads,
                count(case when status = 'FAILED' then 1 end) over (partition by graph_id, language, shape) as failed,
                max(created_at) over (partition by graph_id, language, shape) as last_run
              from query_history
              where created_at >= :since
                and shape <> ''
                and status in ('SUCCESS', 'FAILED')
            ) runs
            where place = 1
            order by total desc, last_run desc limit :limit
            """)
    List<Usage> costliest(LocalDateTime since, int limit);

    /** Chỉ giữ {@code keep} lần chạy gần nhất của mỗi người trên mỗi đồ thị. Câu chưa xong thì chưa xóa. */
    default void trim(long graphId, String username, int keep) {
        newestToDrop(graphId, username, keep).ifPresent(id -> deleteUpTo(graphId, username, id));
    }

    /** Xếp theo cả ba cột của chỉ mục để đi thẳng trên chỉ mục, không phải đọc rồi mới sắp xếp. */
    @Query("""
            select id
            from query_history
            where graph_id = :graphId
              and username = :username
            order by graph_id desc, username desc, id desc limit 1 offset :keep
            """)
    Optional<Long> newestToDrop(long graphId, String username, int keep);

    @Modifying
    @Query("""
            delete from query_history
            where graph_id = :graphId
              and username = :username
              and id <= :id
              and status in ('SUCCESS', 'FAILED')
            """)
    void deleteUpTo(long graphId, String username, long id);

    @Modifying
    @Query("delete from query_history where username = :username")
    void deleteByUsername(String username);

    @Modifying
    @Query("delete from query_history where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
