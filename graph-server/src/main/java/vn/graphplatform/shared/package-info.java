/**
 * Tiện ích dùng chung. Các gói không phụ thuộc miền nghiệp vụ hay HTTP.
 *
 * <ul>
 *   <li>{@code paging}: nhận yêu cầu Paging và trả một Page.</li>
 *   <li>{@code text}: kiểm tra tên và tách từ để tìm kiếm.</li>
 *   <li>{@code runtime}: lập lịch, truy vết và gom các lần ghi.</li>
 *   <li>{@code security}: quản lý bí mật dùng để kết nối dịch vụ.</li>
 *   <li>{@code error}: mã lỗi và ngoại lệ mà các miền dùng chung. Kho chỉ cần gói này.</li>
 * </ul>
 */
@ApplicationModule(allowedDependencies = {})
package vn.graphplatform.shared;

import org.springframework.modulith.ApplicationModule;
