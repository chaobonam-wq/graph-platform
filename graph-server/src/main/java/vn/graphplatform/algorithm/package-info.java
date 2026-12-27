/**
 * Thuật toán đồ thị.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code web}: địa chỉ API: đổi HTTP thành lời gọi dịch vụ</li>
 *   <li>{@code application}: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây</li>
 *   <li>{@code domain}: luật và dữ liệu riêng của miền, chỉ là Java</li>
 *   <li>{@code oltp}: đi từ vài đỉnh và trả lời ngay; {@code oltp.engine} là cách đi mà mọi thuật toán loại này dùng
 *       chung</li>
 *   <li>{@code olap}: tính trên toàn đồ thị ở nền, chia theo loại câu hỏi: {@code centrality} đỉnh nào quan trọng,
 *       {@code community} đỉnh nào cùng nhóm, {@code path} đường đi, {@code structure} hình dạng chung,
 *       {@code embedding} mỗi đỉnh một vector; {@code olap.engine} nạp đồ thị vào bộ nhớ và chia việc cho nhiều
 *       luồng</li>
 *   <li>{@code similar}: dùng các vector đó để tìm đỉnh giống nhau và nói rõ giống ở đâu</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Chạy PageRank:
 *
 * <ol>
 *   <li>{@code web.AlgorithmController} gọi {@code application.AlgorithmService}, vốn gửi một tác vụ nền</li>
 *   <li>{@code application.AlgorithmTask} chạy trên luồng của {@code task}, tìm thuật toán theo tên trong
 *       {@code olap.engine.GlobalAlgorithms}</li>
 *   <li>{@code olap.centrality.PageRank} nạp đồ thị qua {@code olap.engine.AlgorithmRun} rồi tính</li>
 *   <li>kết quả ghi vào kho qua {@link vn.graphplatform.graphdata.api.AlgorithmResults}</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code algorithm/olap/GlobalAlgorithmsTest}, {@code algorithm/oltp/LocalAlgorithmsTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "query::api",
            "query::model",
            "execution::api",
            "execution::session",
            "execution::traversal",
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "task::api",
            "task::event",
            "task::model",
            "catalog::api",
            "catalog::model",
            "auth::api",
            "web::api",
            "shared::paging",
            "shared::error"
        })
package vn.graphplatform.algorithm;

import org.springframework.modulith.ApplicationModule;
