package vn.graphplatform.task.persistence;

import java.util.List;

/**
 * Điều kiện tìm tác vụ của một đồ thị. Chữ rỗng là bỏ qua điều kiện đó. Tác vụ khớp khi tên giống {@code name}, hoặc
 * tên nằm trong {@code names}, hoặc số là {@code id}.
 *
 * @param name mẫu cho {@code like}, viết thường
 * @param names không được rỗng, vì danh sách rỗng làm câu SQL sai cú pháp
 */
public record TaskFilter(
        long graphId, String creator, String type, String status, String name, List<String> names, long id) {}
