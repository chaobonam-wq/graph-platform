package vn.graphplatform.operations.backup.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.operations.backup.domain.Backup;

/** Các bản sao lưu đã có. File của bản sao lưu nằm trên ổ đĩa, bảng này chỉ ghi thông tin. */
public interface BackupRepository extends ListCrudRepository<Backup, Long> {
    Optional<Backup> findBySpaceAndId(String space, long id);

    @Query("""
            select *
            from backup
            where space = :space
              and (:graph = '' or graph = :graph)
            order by id desc limit :size offset :offset
            """)
    List<Backup> page(String space, String graph, long size, long offset);

    @Query("select count(*) from backup where space = :space and (:graph = '' or graph = :graph)")
    long count(String space, String graph);

    /** Những bản do lịch tạo, trừ {@code keep} bản mới nhất. */
    @Query("select * from backup where space = :space and graph = :graph and automatic order by id desc offset :keep")
    List<Backup> old(String space, String graph, int keep);
}
