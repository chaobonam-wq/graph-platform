package vn.graphplatform.ingest.web;

import java.util.LinkedHashMap;
import java.util.Map;
import vn.graphplatform.ingest.format.SourceRow;

/**
 * Một dòng của nguồn để hiện lên màn hình: xem thử nguồn, và xem những dòng không nhập được.
 *
 * @param place dòng này nằm ở đâu trong nguồn
 * @param problem vì sao dòng hỏng, null là dòng đọc được
 * @param cells tên cột → chữ trong ô, null là ô trống
 */
public record SourceRowView(String place, String problem, Map<String, String> cells) {
    public static SourceRowView of(SourceRow row) {
        Map<String, String> cells = new LinkedHashMap<>();
        row.values().forEach((column, value) -> cells.put(column, value == null ? null : SourceRow.text(value)));
        return new SourceRowView(row.place(), row.problem(), cells);
    }
}
