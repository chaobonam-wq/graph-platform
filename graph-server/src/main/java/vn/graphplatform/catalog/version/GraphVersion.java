package vn.graphplatform.catalog.version;

import vn.graphplatform.catalog.model.Graph;

/** Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị. */
public interface GraphVersion {
    /** Tăng phiên bản và giữ đồ thị cho riêng giao dịch này. Phải gọi trước khi đổi schema. */
    Graph nextVersion(long id);
}
