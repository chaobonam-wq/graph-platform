package vn.graphplatform.catalog.event;

import vn.graphplatform.catalog.model.Graph;

/** Toàn bộ đỉnh và cạnh của đồ thị vừa được thay bằng dữ liệu khác, ví dụ từ một bản sao lưu. */
public record GraphReplaced(Graph graph) {}
