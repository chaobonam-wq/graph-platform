package vn.graphplatform.auth.event;

/**
 * Một tài khoản vừa bị xóa, trong cùng giao dịch. Ai giữ dữ liệu theo tên người dùng thì phải bỏ, vì tên này có thể
 * được cấp lại.
 */
public record AccountDeleted(String username) {}
