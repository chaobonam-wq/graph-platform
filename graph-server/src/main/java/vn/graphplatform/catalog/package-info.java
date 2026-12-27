/**
 * Danh mục không gian và đồ thị. Có một đồ thị nghĩa là có một dòng ở đây và một kho dữ liệu trong {@code store}.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code api}: những việc miền khác nhờ làm được</li>
 *   <li>{@code model}: dữ liệu trao qua lại với miền khác</li>
 *   <li>{@code event}: những chuyện miền này báo cho miền khác biết</li>
 *   <li>{@code web}: địa chỉ API: đổi HTTP thành lời gọi dịch vụ</li>
 *   <li>{@code application}: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây</li>
 *   <li>{@code domain}: luật và dữ liệu riêng của miền, chỉ là Java</li>
 *   <li>{@code persistence}: đọc, ghi bảng SQL</li>
 *   <li>{@code storage}: mở kho RocksDB của một đồ thị; chỉ vài miền được dùng, xem {@code package-info} của nó</li>
 *   <li>{@code version}: khóa dòng của đồ thị và tăng số phiên bản, để hai người không cùng lúc đổi một thứ; cũng chỉ
 *       vài miền được dùng</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Tạo một đồ thị:
 *
 * <ol>
 *   <li>{@code web.GraphController} nhận tên</li>
 *   <li>{@code application.GraphService} giữ dòng của không gian, kiểm tra giới hạn, ghi dòng mới vào SQL rồi tạo
 *       kho</li>
 *   <li>{@code event.GraphCreated} báo cho miền khác, trong cùng giao dịch</li>
 *   <li>xóa đồ thị thì {@code application.StoreCleaner} xóa file của kho sau, khi giao dịch đã chắc chắn xong</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code catalog/application/GraphServiceTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "auth::api",
            "auth::model",
            "cluster::event",
            "store::engine",
            "store::error",
            "web::api",
            "shared::paging",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.catalog;

import org.springframework.modulith.ApplicationModule;
