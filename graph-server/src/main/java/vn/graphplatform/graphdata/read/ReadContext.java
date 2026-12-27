package vn.graphplatform.graphdata.read;

import vn.graphplatform.auth.model.Access;
import vn.graphplatform.auth.model.Access.Action;
import vn.graphplatform.graphdata.olap.ShownResults;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.store.session.StoreReader;

/**
 * Những gì mọi phần của một lần đọc dùng chung.
 *
 * @param full toàn bộ schema, chỉ dùng để đọc và ghi byte
 * @param schema phần schema người này được biết. Loại nào không có ở đây thì đỉnh, cạnh của nó cũng không được cho thấy
 */
public record ReadContext(
        StoreReader rows,
        Schema full,
        Schema schema,
        Access access,
        ElementVisibility visibility,
        ElementLoader loader,
        ElementMatcher matcher,
        ShownResults results) {
    /**
     * @param showResults có hiện kết quả tính toán trên đỉnh không. Điểm tính từ cả đồ thị nên chỉ người xem được hết
     * mới thấy
     */
    public static ReadContext of(StoreReader rows, Schema full, Access access, boolean showResults) {
        Schema schema = full.only(access);
        ElementVisibility visibility = new ElementVisibility(rows, full, schema);
        return new ReadContext(
                rows,
                full,
                schema,
                access,
                visibility,
                new ElementLoader(rows, full, visibility),
                new ElementMatcher(full, schema),
                ShownResults.of(rows, full, showResults && access.whole(Action.READ)));
    }
}
