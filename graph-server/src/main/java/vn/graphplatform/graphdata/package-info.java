/**
 * Đỉnh, cạnh và mọi dòng phụ của chúng trong RocksDB. Miền khác vào bằng
 * {@link vn.graphplatform.graphdata.api.GraphDataService}: mở một phiên đọc
 * {@link vn.graphplatform.graphdata.api.GraphReadSession} hoặc một phiên ghi
 * {@link vn.graphplatform.graphdata.api.GraphWriteSession}.
 *
 * <p>Các thư mục:
 *
 * <ul>
 *   <li>{@code api}: những việc miền khác nhờ làm được</li>
 *   <li>{@code model}: dữ liệu trao qua lại với miền khác</li>
 *   <li>{@code web}: địa chỉ API: đổi HTTP thành lời gọi dịch vụ</li>
 *   <li>{@code application}: từng việc người dùng làm được; giao dịch, quyền và sự kiện nằm ở đây</li>
 *   <li>{@code session}: mở và đóng phiên đọc, phiên ghi; phiên chỉ là mặt tiền của {@code read} và {@code write}</li>
 *   <li>{@code read}: đọc đỉnh, cạnh, cạnh quanh một đỉnh, phân trang, ai được thấy gì</li>
 *   <li>{@code write}: ghi đỉnh, cạnh, gộp giá trị, kiểm tra hai đầu của cạnh, thời hạn</li>
 *   <li>{@code index}: chọn chỉ mục cho một điều kiện tìm, đi theo chỉ mục, giữ chỉ mục khớp với dữ liệu</li>
 *   <li>{@code storage}: cách xếp đỉnh, cạnh thành khóa và giá trị, và đọc lần lượt các dòng của kho</li>
 *   <li>{@code olap}: coi kết quả thuật toán như thuộc tính của đỉnh</li>
 *   <li>{@code outbox}: nhớ mỗi giao dịch đã đổi gì, và giữ những thay đổi đang chờ gửi đi</li>
 *   <li>{@code maintenance}: dựng chỉ mục, dọn loại đã xóa, dọn phần hết hạn; mỗi việc một lớp, chạy ở nền</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Thêm một đỉnh:
 *
 * <ol>
 *   <li>{@code web.VertexController} gọi {@code application.VertexService}</li>
 *   <li>{@code session.GraphSessions} mở một giao dịch của kho; đụng người khác thì cả phần việc bên trong được chạy
 *       lại, nên bên trong không được sửa gì ngoài kho</li>
 *   <li>{@code write.VertexWriter} khóa đỉnh, kiểm tra thuộc tính, gộp với giá trị cũ</li>
 *   <li>{@code write.ElementRowWriter} là chỗ duy nhất ghi ra: dòng của đỉnh, dòng theo loại, dòng chỉ mục, tất cả
 *       trong một giao dịch</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code graphdata/ElementTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "schema::api",
            "schema::event",
            "schema::model",
            "task::api",
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::storage",
            "auth::api",
            "auth::model",
            "cluster::event",
            "store::engine",
            "store::model",
            "store::session",
            "store::error",
            "store::bytes",
            "web::api",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.graphdata;

import org.springframework.modulith.ApplicationModule;
