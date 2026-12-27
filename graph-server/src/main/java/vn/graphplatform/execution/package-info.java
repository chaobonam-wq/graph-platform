/**
 * Chạy một việc có giới hạn: bao lâu, đọc bao nhiêu, bao nhiêu việc cùng lúc, dừng giữa chừng được. Truy vấn và thuật
 * toán đều chạy qua đây, bằng {@link vn.graphplatform.execution.api.ExecutionService}.
 *
 * <ul>
 *   <li>{@code api}: cửa vào: chạy một việc, và xem những việc đang chạy</li>
 *   <li>{@code session}: thứ mà việc đang chạy cầm trong tay: đồ thị đã đặt mức dùng, phần giờ còn lại, luồng giúp</li>
 *   <li>{@code traversal}: cách đi trong đồ thị mà truy vấn, thuật toán và AI cùng dùng</li>
 *   <li>{@code runtime}: phần thực hiện: giữ chỗ, đặt giờ, theo dõi việc đang chạy</li>
 * </ul>
 */
@ApplicationModule(
        allowedDependencies = {
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "catalog::model",
            "auth::api",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.execution;

import org.springframework.modulith.ApplicationModule;
