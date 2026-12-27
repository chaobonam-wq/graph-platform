/**
 * Cách mọi miền báo lỗi. Ở đây chỉ nói lỗi thuộc loại nào, không nói gì tới HTTP: cùng một lỗi có thể thành câu trả lời
 * REST, lý do hỏng của một tác vụ nền, hay câu trả lời cho trợ lý AI. Đổi ra mã HTTP là việc của {@code web}.
 */
@NamedInterface("error")
package vn.graphplatform.shared.error;

import org.springframework.modulith.NamedInterface;
