package vn.graphplatform.catalog.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.graphplatform.catalog.domain.UnusedStore;
import vn.graphplatform.catalog.persistence.UnusedStoreRepository;
import vn.graphplatform.store.engine.GraphStores;
import vn.graphplatform.store.error.StoreException;

/** Xóa thư mục của những kho đã bỏ. Danh sách nằm trong SQL nên ứng dụng tắt giữa chừng thì lần sau vẫn xóa tiếp. */
@Component
class StoreCleaner {
    private static final Logger LOG = LoggerFactory.getLogger(StoreCleaner.class);

    private final UnusedStoreRepository unused;
    private final GraphStores stores;

    StoreCleaner(UnusedStoreRepository unused, GraphStores stores) {
        this.unused = unused;
        this.stores = stores;
    }

    @Scheduled(fixedDelayString = "${graph.store.clean-every:30s}")
    void clean() {
        for (UnusedStore old : unused.findAll()) {
            try {
                stores.delete(old.store());
                unused.deleteById(old.id());
            } catch (StoreException e) {
                LOG.warn("Chưa xóa được kho {}, sẽ thử lại sau", old.store(), e);
            }
        }
    }
}
