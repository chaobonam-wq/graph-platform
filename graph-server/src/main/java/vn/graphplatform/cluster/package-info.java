/**
 * Nhiều máy chủ giữ cùng một dữ liệu, mất một máy trong ba thì vẫn đọc ghi được. Mặc định tắt: khi đó
 * {@link vn.graphplatform.cluster.single.SingleServer} đứng thay và không có gì khác đi.
 *
 * <p>Mỗi lúc có một <b>máy chính</b> làm mọi việc. Các máy khác chép theo từng thay đổi của nó, và chuyển yêu cầu nhận
 * được sang cho nó. Các tên gọi khi trình bày: <i>Raft</i> và <i>Replicated State Machine</i> cho dữ liệu đồ thị,
 * <i>Fencing Token</i> cho bảng SQL.
 *
 * <ul>
 *   <li>{@code api}, {@code model}, {@code event}: phần miền khác được dùng</li>
 *   <li>{@code config}: cài đặt của cụm</li>
 *   <li>{@code single}: khi chỉ có một máy chủ</li>
 *   <li>{@code raft}: bầu máy chính, làm theo nhật ký chung, chép dữ liệu cho máy mới</li>
 *   <li>{@code web}: chuyển yêu cầu HTTP sang máy chính, phát dữ liệu cho máy khác tới chép</li>
 * </ul>
 */
@ApplicationModule(
        allowedDependencies = {
            "store::engine",
            "store::error",
            "store::log",
            "web::api",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.cluster;

import org.springframework.modulith.ApplicationModule;
