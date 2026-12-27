package vn.graphplatform.query.cypher.match;

import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.graphdata.api.ResultPart;
import vn.graphplatform.query.cypher.value.Relationship;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Một chỗ trong việc tìm theo một kế hoạch. Dừng ở đó rồi lúc khác, hoặc luồng khác, làm tiếp được.
 *
 * @param at bước phải làm tiếp; bằng số bước của kế hoạch nghĩa là đã khớp xong cả mẫu
 * @param walked những cạnh đã đi ở bước đi nhiều chặng, null là chưa bắt đầu bước
 * @param part bước này chỉ còn phải đọc khúc dữ liệu này, null là chưa đọc gì
 */
public record MatchPlace(int at, Row row, List<Relationship> walked, ResultPart<?> part) {
    public static MatchPlace start(Row row) {
        return new MatchPlace(0, row, null, null);
    }

    /** Chưa bắt đầu tìm. */
    public boolean fresh() {
        return at == 0 && walked == null && part == null;
    }

    /** Làm xong bước này và được dòng {@code found}. */
    public MatchPlace passed(Row found) {
        return new MatchPlace(at + 1, found, null, null);
    }

    /** Vẫn ở bước này, đi thêm một cạnh. */
    MatchPlace walking(Relationship relationship) {
        List<Relationship> longer = new ArrayList<>(walkedSoFar());
        longer.add(relationship);
        return new MatchPlace(at, row, longer, null);
    }

    /** Vẫn ở chỗ này, nhưng chỉ đọc một khúc dữ liệu. */
    MatchPlace only(ResultPart<?> some) {
        return new MatchPlace(at, row, walked, some);
    }

    List<Relationship> walkedSoFar() {
        return walked == null ? List.of() : walked;
    }
}
