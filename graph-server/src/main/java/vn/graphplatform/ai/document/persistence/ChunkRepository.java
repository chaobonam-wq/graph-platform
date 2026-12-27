package vn.graphplatform.ai.document.persistence;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.document.domain.Chunk;

/** Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn. */
public interface ChunkRepository extends ListCrudRepository<Chunk, Long> {
    List<Chunk> findByDocumentIdOrderBySeq(long documentId);

    @Query("select * from document_chunk where document_id = :documentId and seq > :after order by seq limit :size")
    List<Chunk> page(long documentId, long after, long size);

    /** Những đoạn chưa có vector của mô hình này, đoạn của cùng tài liệu đứng liền nhau. */
    @Query("""
            select c.*
            from document_chunk c
            join document d on d.id = c.document_id
            where d.graph_id = :graphId
              and (c.embedded_by is null or c.embedded_by <> :model)
            order by c.document_id, c.seq limit :size
            """)
    List<Chunk> withoutVector(long graphId, String model, int size);

    @Query("""
            select count(*)
            from document_chunk c
            join document d on d.id = c.document_id
            where d.graph_id = :graphId
              and (c.embedded_by is null or c.embedded_by <> :model)
            """)
    long countWithoutVector(long graphId, String model);

    @Modifying
    @Query("update document_chunk set vector = :vector, embedded_by = :model where id = :id")
    void embed(long id, byte[] vector, String model);
}
