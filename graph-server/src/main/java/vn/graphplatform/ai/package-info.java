/**
 * Dùng mô hình ngôn ngữ lớn với đồ thị. Miền này không tự đọc hay ghi đồ thị: hỏi thì qua {@code query} ở chế độ chỉ
 * đọc, ghi thì qua {@code graphdata} sau khi có người duyệt. Các việc khác hẳn nhau nên chia theo việc trước, bên trong
 * mỗi việc lại chia {@code web}, {@code application}, {@code domain}, {@code persistence} như mọi miền.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code web}: người này dùng được phần AI nào, hỏi chung cho cả miền</li>
 *   <li>{@code ask}: viết câu truy vấn từ câu hỏi bằng lời</li>
 *   <li>{@code answer}: trả lời câu hỏi dựa trên đồ thị và tài liệu (GraphRAG)</li>
 *   <li>{@code document}: tài liệu của một đồ thị, tìm theo từ và theo nghĩa</li>
 *   <li>{@code extract}: tìm đỉnh và cạnh trong văn bản, để người duyệt rồi mới ghi</li>
 *   <li>{@code gateway}: cửa duy nhất ra dịch vụ AI, dùng chung cho mọi việc: quản trị viên chọn mô hình nào, dặn nó
 *       điều gì, và {@code AiGateway} gửi câu hỏi đi</li>
 *   <li>{@code mcp}: cho trợ lý AI bên ngoài dùng đồ thị</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Hỏi một câu bằng lời:
 *
 * <ol>
 *   <li>{@code answer.web.AnswerController} mở một luồng SSE rồi gọi {@code answer.application.AnswerService}</li>
 *   <li>{@code ask.application.QueryWriter} nhờ mô hình viết câu Cypher và kiểm tra câu đó; {@code AnswerService} chạy
 *       nó ở chế độ chỉ đọc</li>
 *   <li>{@code answer.application.GraphSearch} và {@code document.application.DocumentSearch} tìm thêm quanh những tên
 *       trong câu hỏi</li>
 *   <li>{@code gateway.integration.AiGateway} gửi câu hỏi kèm những gì tìm được cho mô hình, và chuyển từng phần câu
 *       trả lời về trình duyệt</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code ai/answer/AnswerTest}.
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
            "auth::model",
            "web::api",
            "shared::paging",
            "shared::security",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.ai;

import org.springframework.modulith.ApplicationModule;
