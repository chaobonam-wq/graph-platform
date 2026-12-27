package vn.graphplatform.ai.extract.persistence;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.extract.domain.Proposal;

/** Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh. */
public interface ProposalRepository extends ListCrudRepository<Proposal, Long> {
    /** @param creator rỗng là của mọi người */
    @Query("select count(*) from proposal where graph_id = :graphId and (:creator = '' or creator = :creator)")
    long count(long graphId, String creator);

    /** Không lấy văn bản gốc, vì nó có thể rất dài mà danh sách không cần. */
    @Query("""
            select id, graph_id, name, document_id, null as content, note, total, done, status, message,
              task_id, creator, created_at, updated_at
            from proposal
            where graph_id = :graphId
              and (:creator = '' or creator = :creator)
            order by id desc limit :size offset :offset
            """)
    List<Proposal> page(long graphId, String creator, long size, long offset);

    /** Tác vụ dừng mà chưa đọc hết. */
    @Modifying
    @Query("""
            update proposal
            set status = 'STOPPED', message = coalesce(:message, message)
            where task_id = :taskId
              and status = 'READING'
            """)
    void stopped(long taskId, String message);

    @Modifying
    @Query("delete from proposal where graph_id = :graphId")
    void deleteByGraph(long graphId);

    @Modifying
    @Query("update proposal set creator = '(đã xóa)' where creator = :username")
    void forget(String username);
}
