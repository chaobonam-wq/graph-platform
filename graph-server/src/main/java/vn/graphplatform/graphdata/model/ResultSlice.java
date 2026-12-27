package vn.graphplatform.graphdata.model;

import java.util.List;

/**
 * Một phần của một kết quả lớn.
 *
 * @param next chỗ để đọc tiếp, null là đã hết
 */
public record ResultSlice<T>(List<T> items, String next) {}
