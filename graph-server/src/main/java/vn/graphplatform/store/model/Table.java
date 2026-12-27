package vn.graphplatform.store.model;

/** Các bảng của một đồ thị. Mỗi bảng là một column family của RocksDB, khóa được xếp theo thứ tự byte. */
public enum Table {
    /** ID đỉnh → nội dung đỉnh. */
    VERTEX,
    /** Đỉnh nguồn, nhãn, khóa sắp xếp, đỉnh đích → nội dung cạnh. */
    OUT,
    /** Như OUT nhưng nhìn từ đỉnh đích, để đi ngược chiều cạnh cũng nhanh như đi xuôi. */
    IN,
    /** Nhãn → các đỉnh hoặc cạnh mang nhãn đó. */
    LABEL,
    /** Chỉ mục, giá trị → các đỉnh hoặc cạnh có giá trị đó. */
    INDEX,
    /** Thời điểm hết hạn → đỉnh hoặc cạnh. */
    EXPIRY,
    /** Thuộc tính OLAP, ID đỉnh → giá trị do thuật toán tính ra. */
    OLAP,
    /** Tên → ghi chú nhỏ mà miền ở trên muốn ghi cùng lúc với dữ liệu, ví dụ đã nhập tới đâu. */
    NOTE,
    /** Số thứ tự → những đỉnh, cạnh vừa đổi, đang chờ gửi cho hệ thống khác. */
    CHANGE
}
