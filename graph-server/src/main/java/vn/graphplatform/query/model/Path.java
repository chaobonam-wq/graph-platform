package vn.graphplatform.query.model;

import java.util.List;
import java.util.Set;

/**
 * Một đường đi: đỉnh, cạnh, đỉnh, cạnh… theo thứ tự đi qua. Gremlin còn cho phép cả giá trị thường nằm trong đó.
 *
 * @param labels tên đặt bằng {@code as()} cho từng bước, chỉ Gremlin mới có
 */
public record Path(List<Object> steps, List<Set<String>> labels) {
    public Path(List<Object> steps) {
        this(steps, steps.stream().map(step -> Set.<String>of()).toList());
    }
}
