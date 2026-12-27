package vn.graphplatform.catalog.event;

import vn.graphplatform.catalog.model.Graph;

/** Đồ thị {@code copy} vừa được chép ra từ {@code source}. */
public record GraphCloned(Graph source, Graph copy) {}
