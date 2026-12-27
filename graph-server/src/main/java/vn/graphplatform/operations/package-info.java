/**
 * Vận hành: theo dõi máy chủ, nhật ký ai đã làm gì, sao lưu và khôi phục, tài liệu API. Ba việc đầu không dính gì tới
 * nhau nên chia theo việc trước, bên trong mỗi việc lại chia {@code web}, {@code application}, {@code domain},
 * {@code persistence} như mọi miền.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code audit}: nhật ký: ai đã làm gì, lúc nào, có được không</li>
 *   <li>{@code backup}: sao lưu, khôi phục, lịch sao lưu, dọn kho</li>
 *   <li>{@code monitor}: máy chủ khỏe hay yếu, đang chạy những gì, và từ chối bớt khi sắp hết bộ nhớ</li>
 *   <li>{@code application}, {@code web}: phần các việc trên dùng chung: tên hiển thị, việc làm quanh mọi yêu cầu,
 *       tài liệu API</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Sao lưu một đồ thị:
 *
 * <ol>
 *   <li>{@code backup.web.BackupController} gọi {@code backup.application.BackupService}, vốn gửi một tác vụ nền</li>
 *   <li>{@code backup.application.BackupTasks} chạy trên luồng của {@code task} và kiểm lại quyền của người gửi</li>
 *   <li>{@code backup.application.GraphSnapshots} chụp schema, biến và kho của cùng một thời điểm</li>
 *   <li>{@code backup.application.BackupFiles} nén thành một file, rồi {@code BackupService} ghi dòng vào SQL</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code operations/backup/application/BackupTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "query::api",
            "query::model",
            "execution::api",
            "schema::api",
            "task::api",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::storage",
            "catalog::version",
            "auth::api",
            "auth::event",
            "cluster::api",
            "cluster::model",
            "cluster::event",
            "store::engine",
            "store::model",
            "store::error",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.operations;

import org.springframework.modulith.ApplicationModule;
