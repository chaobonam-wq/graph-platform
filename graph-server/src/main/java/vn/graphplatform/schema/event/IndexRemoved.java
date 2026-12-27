package vn.graphplatform.schema.event;

import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;

/** Vừa bỏ một chỉ mục. Các dòng của nó cần được dọn. */
public record IndexRemoved(Graph graph, Label label, Index index) {}
