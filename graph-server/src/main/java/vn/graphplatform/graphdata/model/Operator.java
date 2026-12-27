package vn.graphplatform.graphdata.model;

/** Cách so sánh trong một điều kiện tìm kiếm. */
public enum Operator {
    EQ,
    NEQ,
    GT,
    GTE,
    LT,
    LTE,
    /** Nhỏ hơn giá trị thứ nhất hoặc lớn hơn giá trị thứ hai. */
    OUTSIDE,
    /** Bằng một trong các giá trị. */
    IN,
    /** Danh sách hoặc tập hợp có chứa giá trị. */
    CONTAINS,
    /** Chữ có chứa mọi từ, không phân biệt hoa thường và dấu. */
    SEARCH
}
