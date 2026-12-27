package vn.graphplatform.graphdata.model;

import vn.graphplatform.schema.model.Index;

/**
 * Tìm theo một số điều kiện thì phải đọc chừng nào. Dùng để so các cách tìm với nhau trước khi đọc thật.
 *
 * @param index chỉ mục sẽ được dùng, null nếu phải đọc hết cả loại
 * @param key điều kiện nói rõ mọi khóa chính nên tính ra ngay được ID
 * @param rows khoảng bao nhiêu dòng phải đọc
 */
public record SearchEstimate(Index index, boolean key, long rows) {}
