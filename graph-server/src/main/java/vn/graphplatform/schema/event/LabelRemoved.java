package vn.graphplatform.schema.event;

import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Label;

/** Vừa xóa một loại. Mọi đỉnh hoặc cạnh của nó cần được dọn. */
public record LabelRemoved(Graph graph, Label label) {}
