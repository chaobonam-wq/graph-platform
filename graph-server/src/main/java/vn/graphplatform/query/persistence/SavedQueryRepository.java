package vn.graphplatform.query.persistence;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.query.domain.SavedQuery;
import vn.graphplatform.query.model.Language;

/** Các câu truy vấn mà mỗi người lưu lại để dùng sau. */
public interface SavedQueryRepository extends ListCrudRepository<SavedQuery, Long> {
    List<SavedQuery> findByGraphIdAndUsernameAndLanguageOrderByIdDesc(long graphId, String username, Language language);

    @Modifying
    @Query("delete from saved_query where username = :username")
    void deleteByUsername(String username);

    @Modifying
    @Query("delete from saved_query where graph_id = :graphId")
    void deleteByGraph(long graphId);
}
