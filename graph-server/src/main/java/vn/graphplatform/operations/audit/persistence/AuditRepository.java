package vn.graphplatform.operations.audit.persistence;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.operations.audit.domain.AuditEntry;

/** Nhật ký ai đã làm gì. Chỉ thêm và đọc, cùng một câu xóa những dòng đã quá hạn giữ. */
public interface AuditRepository extends ListCrudRepository<AuditEntry, Long> {
    /** Điều kiện nào là chữ rỗng thì bỏ qua điều kiện đó. */
    String MATCHING = """
             from audit_log
            where (:#{#wanted.username()} = '' or position(lower(:#{#wanted.username()}) in lower(username)) > 0)
              and (:#{#wanted.action()} = '' or action = :#{#wanted.action()})
              and (:#{#wanted.space()} = '' or space in (:#{#wanted.spaces()}))
              and (:#{#wanted.graph()} = '' or graph in (:#{#wanted.graphs()}))
              and status >= :#{#wanted.status()}
              and created_at >= :#{#wanted.start()}
              and created_at < :#{#wanted.stop()}
            """;

    @Query("select *" + MATCHING + "order by id desc limit :size offset :offset")
    List<AuditEntry> page(AuditCriteria wanted, long size, long offset);

    @Query("select count(*)" + MATCHING)
    long count(AuditCriteria wanted);

    @Modifying
    @Query("delete from audit_log where created_at < :before")
    int deleteBefore(LocalDateTime before);
}
