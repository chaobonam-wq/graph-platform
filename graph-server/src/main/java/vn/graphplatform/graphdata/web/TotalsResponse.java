package vn.graphplatform.graphdata.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import vn.graphplatform.graphdata.application.GraphStatistics.Counts;

/** Hai con số ở đầu màn hình đồ thị. Hai tên đầu viết liền vì màn hình đọc như vậy. */
record TotalsResponse(
        @JsonProperty("vertexcount") long vertices,
        @JsonProperty("edgecount") long edges,
        LocalDateTime date,
        boolean approximate,
        long scanLimit) {
    public static TotalsResponse of(Counts counts) {
        return new TotalsResponse(
                counts.vertexCount(), counts.edgeCount(), counts.time(), counts.approximate(), counts.limit());
    }
}
