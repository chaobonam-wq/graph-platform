package vn.graphplatform.auth.event;

/**
 * Vừa có người đi qua máy chủ danh tính bên ngoài. Báo riêng để ghi nhật ký, vì việc này không đi qua hàm nào của
 * controller.
 *
 * @param username rỗng nếu chưa kịp biết là ai
 * @param status mã trả lời, từ 400 trở lên là không vào được
 */
public record ExternalSignIn(String username, String address, String what, int status) {}
