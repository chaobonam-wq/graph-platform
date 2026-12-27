package vn.graphplatform.query.cypher.plan;

import java.util.Set;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.schema.model.Index;

/**
 * Một cách tìm trong kho (Access Path): ra khoảng bao nhiêu, tốn chừng nào.
 *
 * @param reads số dòng phải đọc; đọc xong mới lọc thì số này lớn hơn {@code rows}
 * @param index chỉ mục được dùng, null là không dùng cái nào
 * @param direct tới thẳng nơi cần tìm bằng ID hoặc khóa chính
 * @param counted những điều kiện đã được tính vào số dòng này
 */
record AccessPath(double rows, double reads, double cost, Index index, boolean direct, Set<Expr> counted) {}
