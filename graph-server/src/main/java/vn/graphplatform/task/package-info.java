/**
 * Hàng đợi tác vụ nền: chạy, theo dõi, hủy. Không biết từng loại tác vụ tính cái gì: miền nào có việc thì đưa vào một
 * {@link vn.graphplatform.task.api.TaskHandler}.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code api}: những việc miền khác nhờ làm được</li>
 *   <li>{@code model}: dữ liệu trao qua lại với miền khác</li>
 *   <li>{@code event}: những chuyện miền này báo cho miền khác biết</li>
 *   <li>{@code web}: địa chỉ API: đổi HTTP thành lời gọi dịch vụ</li>
 *   <li>{@code application}: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây</li>
 *   <li>{@code persistence}: đọc, ghi bảng SQL</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Một tác vụ:
 *
 * <ol>
 *   <li>miền có việc gọi {@link vn.graphplatform.task.api.BackgroundTasks}{@code .submit} trong giao dịch của mình</li>
 *   <li>{@code application.TaskService} ghi một dòng và phát {@code TaskSubmitted}; giao dịch đó xong thì
 *       {@code application.TaskRunner} mới được đánh thức</li>
 *   <li>từ đây việc chạy trên một luồng khác, với đúng danh tính của người gửi</li>
 *   <li>{@code TaskRunner} gọi {@code TaskHandler} đúng loại, rồi ghi kết quả hoặc lý do hỏng</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code task/application/TaskTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "auth::model",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::error"
        })
package vn.graphplatform.task;

import org.springframework.modulith.ApplicationModule;
