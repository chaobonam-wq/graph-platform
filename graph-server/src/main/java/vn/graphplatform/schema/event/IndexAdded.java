package vn.graphplatform.schema.event;

import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;

/**
 * Dữ liệu có sẵn của một loại cần được đưa vào chỉ mục này.
 *
 * @param again chỉ mục đã có từ trước và đang được dựng lại, không phải vừa thêm
 */
public record IndexAdded(Graph graph, Label label, Index index, boolean again) {}
