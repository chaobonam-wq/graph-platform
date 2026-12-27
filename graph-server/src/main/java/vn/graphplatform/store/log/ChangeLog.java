package vn.graphplatform.store.log;

import java.util.function.LongPredicate;

/**
 * Nhật ký chung của các máy chủ. Chạy nhiều máy thì mọi thay đổi vào đây trước, theo một thứ tự duy nhất, rồi máy nào
 * cũng làm theo đúng thứ tự đó. Miền {@code cluster} cắm phần thật vào; chạy một máy thì không có.
 */
public interface ChangeLog {
    /** Máy này còn được ghi không. Không còn thì báo {@code NotLeadingException}. */
    void check();

    /**
     * Trả về khi đa số máy chủ đã giữ thay đổi này và máy này đã làm theo xong.
     *
     * @param shortcut cách làm nhanh ở chính máy này, nhận số thứ tự của thay đổi và trả lời có làm được không. Không
     *     làm được, hoặc null, thì thay đổi được làm lại từ nội dung trong nhật ký như ở những máy khác
     */
    void append(Change change, LongPredicate shortcut);
}
