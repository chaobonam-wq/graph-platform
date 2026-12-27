package vn.graphplatform.catalog.persistence;

import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.catalog.domain.UnusedStore;

/** Các kho dữ liệu không còn đồ thị nào dùng, chờ được xóa khỏi ổ đĩa. */
public interface UnusedStoreRepository extends ListCrudRepository<UnusedStore, Long> {}
