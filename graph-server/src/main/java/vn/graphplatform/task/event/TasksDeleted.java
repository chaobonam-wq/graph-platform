package vn.graphplatform.task.event;

import java.util.List;
import vn.graphplatform.catalog.model.Graph;

/** Người dùng đã xóa các tác vụ này. */
public record TasksDeleted(Graph graph, List<Long> ids) {}
