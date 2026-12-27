package vn.graphplatform.web.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Tên việc được ghi vào nhật ký mỗi khi địa chỉ API này được gọi. Mọi địa chỉ không phải GET đều phải có nhãn này, có
 * kiểm thử canh. Tên trống nghĩa là chỉ đọc nên không ghi.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {
    /** Tên thuộc tính của yêu cầu, nói ai đang làm khi họ chưa đăng nhập. */
    String WHO = "audit.who";
    /** Tên thuộc tính của yêu cầu, chứa một {@link Done}, cho những yêu cầu không đi vào hàm nào gắn nhãn này được. */
    String DONE = "audit.done";

    /**
     * Việc đã làm và làm trên đồ thị nào.
     *
     * @param status kết quả thật của việc, vì có giao thức trả lỗi về trong một câu trả lời mang mã 200
     */
    record Done(String what, String space, String graph, int status) {}

    String value();

    /**
     * Việc này có thể xảy ra hàng nghìn lần mỗi giây, như chạy câu truy vấn. Nhật ký của nó được gom lại rồi ghi sau
     * vài phần nghìn giây, thay vì bắt mỗi lần chạy phải chờ ổ đĩa. Việc quản trị thì không đánh dấu: phải ghi xong mới
     * trả lời.
     */
    boolean often() default false;
}
