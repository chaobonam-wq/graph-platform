/**
 * Ai được vào và được làm gì: tài khoản, thành viên, vai trò, đăng nhập, mã truy cập.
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
 *   <li>{@code integration}: đăng nhập bằng tài khoản công ty và nhận JWT, theo chuẩn OpenID Connect</li>
 *   <li>{@code security}: gắn việc đăng nhập và kiểm quyền vào Spring Security</li>
 * </ul>
 *
 * <p>Đọc mã thì bắt đầu từ đây. Một lần đăng nhập:
 *
 * <ol>
 *   <li>{@code web.LoginController} nhận tên và mật khẩu</li>
 *   <li>{@code application.LoginService} nhờ {@code application.PasswordVerifier} so mật khẩu;
 *       {@code application.LoginGuard} đếm số lần sai và khóa tạm khi sai nhiều</li>
 *   <li>{@code application.SessionService} mở phiên; từ đó mỗi yêu cầu đi qua {@code security.AccessFilter}</li>
 *   <li>nhãn {@link vn.graphplatform.auth.api.Allow} trên hàm controller hỏi {@code application.PermissionEvaluator}
 *       người này có được làm không</li>
 * </ol>
 *
 * <p>Bài thử đi hết đường đó: {@code auth/web/AccountApiTest}, {@code auth/PermissionTest}.
 */
@ApplicationModule(
        allowedDependencies = {
            "cluster::api",
            "cluster::event",
            "web::api",
            "shared::paging",
            "shared::runtime",
            "shared::text",
            "shared::error"
        })
package vn.graphplatform.auth;

import org.springframework.modulith.ApplicationModule;
