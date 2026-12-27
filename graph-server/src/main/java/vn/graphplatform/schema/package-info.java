/**
 * Khai báo thuộc tính, loại đỉnh, loại cạnh và chỉ mục.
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
 *   <li>{@code script}: đọc và viết câu lệnh schema dạng chữ</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Thêm một loại đỉnh:
 *
 * <ol>
 *   <li>{@code web.VertexLabelController} đọc form</li>
 *   <li>{@code application.SchemaService} khóa đồ thị, đọc schema từ {@code persistence.SchemaStorage} ra một bản
 *       nháp</li>
 *   <li>{@code domain.SchemaDraft} sửa bản nháp theo luật ở {@code domain.LabelRules} và {@code domain.IndexRules}</li>
 *   <li>lưu phần đã khác, tăng phiên bản, rồi phát sự kiện: có chỉ mục mới thì {@code graphdata} dựng chỉ mục ở
 *       nền</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code schema/domain/SchemaDraftTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "catalog::api",
            "catalog::event",
            "catalog::model",
            "catalog::version",
            "auth::api",
            "auth::model",
            "web::api",
            "shared::paging",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.schema;

import org.springframework.modulith.ApplicationModule;
