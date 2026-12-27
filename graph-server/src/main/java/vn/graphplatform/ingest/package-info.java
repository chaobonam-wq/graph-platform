/**
 * Nhập dữ liệu từ bên ngoài vào đồ thị, xuất ra lại, và báo cho bên ngoài biết đồ thị vừa đổi gì. Không miền nào gọi
 * vào đây. Miền này có nhiều việc khác hẳn nhau nên chia theo việc trước, bên trong mỗi việc lại chia {@code web},
 * {@code application}, {@code domain}, {@code persistence} như mọi miền.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code datasource}: các nguồn người dùng đã khai báo</li>
 *   <li>{@code job}: việc nhập: khi nào chạy, chạy tới đâu</li>
 *   <li>{@code relational}: đọc khóa chính, khóa ngoại của một cơ sở dữ liệu hoặc một bộ file để dựng cả đồ thị</li>
 *   <li>{@code sample}: bộ dữ liệu mẫu</li>
 *   <li>{@code export}: xuất ra CSV</li>
 *   <li>{@code publish}: gửi mỗi lần đổi đỉnh, cạnh ra Kafka</li>
 *   <li>{@code web}: những dạng trả lời mà vài việc ở trên dùng chung: tải file CSV, xem một dòng của nguồn</li>
 *   <li>{@code connector}: lõi: nối tới từng loại nguồn (file, HDFS, cơ sở dữ liệu, Kafka, đồ thị khác) và đọc ra các
 *       dòng. Khác với {@code datasource}, là nơi giữ lời khai báo của người dùng về nguồn</li>
 *   <li>{@code format}: lõi: đọc và viết CSV, JSON, Excel</li>
 *   <li>{@code load}: lõi: biến dòng của nguồn thành đỉnh và cạnh</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Chạy một việc nhập:
 *
 * <ol>
 *   <li>{@code job.web.ImportController} gọi {@code job.application.ImportRunService}, vốn gửi một tác vụ nền</li>
 *   <li>{@code job.application.ImportRunner} chạy trên luồng của {@code task}, gọi {@code load.Importer}</li>
 *   <li>{@code load.Importer} đọc từng đợt dòng; mỗi đợt là một giao dịch, ghi cả dữ liệu lẫn chỗ đã đọc tới, nên đứt
 *       giữa chừng thì chạy tiếp đúng chỗ</li>
 *   <li>{@code load.RowWriter} đổi một dòng thành đỉnh, cạnh theo {@code load.Mapping}; dòng hỏng được ghi ra file
 *       lỗi</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code ingest/job/application/ImporterTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "graphdata::api",
            "graphdata::model",
            "schema::api",
            "schema::model",
            "task::api",
            "task::event",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::security",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.ingest;

import org.springframework.modulith.ApplicationModule;
