package vn.graphplatform.query.domain;

import java.util.List;
import vn.graphplatform.graphdata.model.Condition;
import vn.graphplatform.graphdata.model.Direction;

/**
 * Yêu cầu mở rộng một đỉnh: đi theo những cạnh nào để thêm vào hình.
 *
 * @param edgeLabels những loại cạnh được đi theo, rỗng là mọi loại
 * @param conditions điều kiện về thuộc tính của cạnh, rỗng là cạnh nào cũng được
 */
public record VertexExpansion(
        String vertexLabel, Object vertexId, List<String> edgeLabels, Direction direction, List<Condition> conditions) {
    public boolean everyLabel() {
        return edgeLabels.isEmpty();
    }
}
