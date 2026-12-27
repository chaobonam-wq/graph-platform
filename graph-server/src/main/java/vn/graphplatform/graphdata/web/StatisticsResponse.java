package vn.graphplatform.graphdata.web;

import java.time.LocalDateTime;
import java.util.Map;
import vn.graphplatform.graphdata.application.GraphStatistics.Counts;

/** @param storage dung lượng, tính bằng KB */
record StatisticsResponse(
        long vertexCount,
        long edgeCount,
        Map<String, Long> vertices,
        Map<String, Long> edges,
        boolean approximate,
        long scanLimit,
        long storage,
        LocalDateTime updateTime) {
    public static StatisticsResponse of(Counts counts, long storage) {
        return new StatisticsResponse(
                counts.vertexCount(),
                counts.edgeCount(),
                counts.vertices(),
                counts.edges(),
                counts.approximate(),
                counts.limit(),
                storage,
                counts.time());
    }
}
