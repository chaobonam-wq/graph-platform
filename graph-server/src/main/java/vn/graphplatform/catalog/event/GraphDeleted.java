package vn.graphplatform.catalog.event;

import vn.graphplatform.catalog.model.Graph;

/** Đồ thị vừa bị xóa. */
public record GraphDeleted(Graph graph) {}
