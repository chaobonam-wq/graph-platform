package vn.graphplatform.schema.web;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.ArrayList;
import java.util.List;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;

/** Schema dưới dạng trả về cho giao diện. Chỉ mục đang bị dọn thì với người dùng coi như đã mất. */
final class SchemaViews {
    private SchemaViews() {}

    /** @param children tên các loại con, chỉ có khi đây là loại cha */
    record EdgeLabelView(@JsonUnwrapped EdgeLabel label, List<String> children) {}

    /**
     * @param owner tên loại có chỉ mục này
     * @param ownerType {@code VERTEX_LABEL} hoặc {@code EDGE_LABEL}
     */
    record IndexView(
            String owner, String ownerType, @JsonUnwrapped Index index) {
        /** Gõ tên loại hay tên chỉ mục đều tìm ra. */
        String searchedText() {
            return owner + " " + index.name();
        }
    }

    static Label withoutDeletedIndexes(Label label) {
        return label.with(aliveIndexes(label));
    }

    static EdgeLabelView edgeLabel(Schema schema, EdgeLabel label) {
        List<String> children = List.of();
        if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
            children = schema.family(label).stream().map(EdgeLabel::name).toList();
        }
        return new EdgeLabelView((EdgeLabel) withoutDeletedIndexes(label), children);
    }

    static List<IndexView> indexes(Schema schema, boolean ofVertices) {
        String ownerType = ofVertices ? "VERTEX_LABEL" : "EDGE_LABEL";
        List<? extends Label> labels = ofVertices ? schema.vertexLabels() : schema.edgeLabels();
        List<IndexView> views = new ArrayList<>();
        for (Label label : labels) {
            for (Index index : aliveIndexes(label)) {
                views.add(new IndexView(label.name(), ownerType, index));
            }
        }
        return views;
    }

    private static List<Index> aliveIndexes(Label label) {
        return label.propertyIndexes().stream()
                .filter(index -> index.status() != Status.DELETING)
                .toList();
    }
}
