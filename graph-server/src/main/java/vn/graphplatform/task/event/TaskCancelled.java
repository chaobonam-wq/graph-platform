package vn.graphplatform.task.event;

import vn.graphplatform.catalog.model.Graph;

/** Người dùng vừa hủy tác vụ này, trong cùng giao dịch. */
public record TaskCancelled(Graph graph, long id) {}
