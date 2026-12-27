package vn.graphplatform.ai.document.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.document.domain.Document;

/** Các tài liệu người dùng đưa lên cho một đồ thị. */
public interface DocumentRepository extends ListCrudRepository<Document, Long> {
    /** Số đoạn đã có vector của mô hình đang dùng. */
    record Embedded(long documentId, int vectors) {}

    List<Document> findByGraphIdOrderByIdDesc(long graphId);

    Optional<Document> findByGraphIdAndName(long graphId, String name);

    @Query("""
            select document_id, count(*) as vectors
            from document_chunk
            where embedded_by = :model
              and document_id in (select id from document where graph_id = :graphId)
            group by document_id
            """)
    List<Embedded> embedded(long graphId, String model);

    @Modifying
    @Query("update document set version = version + 1, problem = :problem where id = :id")
    void changed(long id, String problem);

    @Modifying
    @Query("delete from document where graph_id = :graphId")
    void deleteByGraph(long graphId);

    @Modifying
    @Query("update document set creator = '(đã xóa)' where creator = :username")
    void forget(String username);
}
