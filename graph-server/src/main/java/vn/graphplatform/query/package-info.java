/**
 * Hỏi dữ liệu bằng Gremlin hoặc Cypher, và ghi lịch sử. Thêm ngôn ngữ mới là thêm một
 * {@link vn.graphplatform.query.api.QueryEngine}.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code api}: những việc miền khác nhờ làm được</li>
 *   <li>{@code model}: dữ liệu trao qua lại với miền khác</li>
 *   <li>{@code web}: địa chỉ API: đổi HTTP thành lời gọi dịch vụ</li>
 *   <li>{@code application}: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây</li>
 *   <li>{@code domain}: luật và dữ liệu riêng của miền, chỉ là Java</li>
 *   <li>{@code persistence}: đọc, ghi bảng SQL</li>
 *   <li>{@code cypher}: bộ chạy Cypher tự viết, chia theo thứ tự xử lý: {@code syntax} đọc câu thành cây, {@code check}
 *       kiểm tra nghĩa, {@code plan} chọn đường rẻ nhất, {@code match} tìm mẫu, {@code eval} tính biểu thức,
 *       {@code operator} gộp và sắp xếp, {@code run} nối các bước lại; {@code value} là các giá trị đi qua lúc chạy,
 *       {@code profile} đo từng bước</li>
 *   <li>{@code gremlin}: chạy Gremlin trên TinkerPop</li>
 *   <li>{@code search}: tìm đỉnh theo tên, cho ô tìm kiếm và cho hỏi đáp bằng AI</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Chạy một câu Cypher:
 *
 * <ol>
 *   <li>{@code web.QueryController} gọi {@code application.QueryService}</li>
 *   <li>{@code execution.api.ExecutionService} giữ chỗ, đặt giới hạn thời gian và số dòng đọc</li>
 *   <li>{@code cypher.CypherEngine} đọc và kiểm tra câu</li>
 *   <li>{@code cypher.run.Interpreter} chạy; chỗ nào có MATCH thì {@code cypher.plan.Planner} chọn đường và
 *       {@code cypher.match.PatternMatcher} đi theo</li>
 *   <li>{@code application.QueryLog} ghi lại câu đã chạy, mất bao lâu, có hỏng không</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code query/cypher/CypherTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "execution::api",
            "execution::session",
            "execution::traversal",
            "graphdata::api",
            "graphdata::model",
            "schema::model",
            "task::api",
            "task::model",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "auth::api",
            "auth::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.query;

import org.springframework.modulith.ApplicationModule;
