package vn.graphplatform.catalog.event;

import vn.graphplatform.catalog.model.Graph;

/** Đồ thị vừa được tạo. {@code template} là tên mẫu cấu trúc cần áp dụng, null nếu không chọn mẫu. */
public record GraphCreated(Graph graph, String template) {}
