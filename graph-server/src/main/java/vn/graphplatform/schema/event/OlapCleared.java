package vn.graphplatform.schema.event;

import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.PropertyKey;

/** Mọi giá trị của thuộc tính OLAP này không dùng nữa. Khai báo có thể vẫn còn, hoặc vừa bị xóa. */
public record OlapCleared(Graph graph, PropertyKey key) {}
