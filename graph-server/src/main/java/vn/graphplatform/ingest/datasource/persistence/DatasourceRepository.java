package vn.graphplatform.ingest.datasource.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.datasource.domain.Datasource;

/** Các nguồn dữ liệu của một không gian. Mật khẩu của nguồn được mã hóa trước khi lưu. */
public interface DatasourceRepository extends ListCrudRepository<Datasource, Long> {
    List<Datasource> findBySpaceOrderByIdDesc(String space);

    Optional<Datasource> findBySpaceAndName(String space, String name);

    List<Datasource> findByType(Source.Type type);

    /** Giữ dòng này tới hết giao dịch rồi trả về bản mới nhất. */
    @Query("select * from datasource where id = :id for update")
    Optional<Datasource> hold(long id);

    @Query("select count(*) from import_job where datasource_id = :id")
    long countJobs(long id);

    /** Mỗi việc nhập của không gian này một dòng, ghi nguồn mà việc đó dùng. */
    @Query("""
            select j.datasource_id
            from import_job j
            join datasource d on d.id = j.datasource_id
            where d.space = :space
            """)
    List<Long> usedIn(String space);

    @Modifying
    @Query("update datasource set creator = '(đã xóa)' where creator = :username")
    void forget(String username);
}
