package vn.graphplatform.execution.session;

import java.time.Duration;

/**
 * Những luồng rảnh có thể giúp một câu chạy nhanh hơn. Cả máy chủ dùng chung, nên lúc đông việc thì có thể không mượn
 * được luồng nào.
 */
public interface HelperThreads {
    /** Không có ai giúp: câu chạy trên một luồng. */
    HelperThreads NONE = new HelperThreads() {
        @Override
        public int most() {
            return 0;
        }

        @Override
        public boolean run(Runnable work) {
            return false;
        }
    };

    /** Câu chạy lâu hơn thế này mới đáng gọi thêm luồng. Câu nhanh mà gọi thì chỉ chậm đi. */
    default Duration patience() {
        return Duration.ofMillis(2);
    }

    /** Một câu mượn được nhiều nhất bao nhiêu luồng. */
    int most();

    /** Giao việc cho một luồng rảnh. Trả về false nếu không còn luồng nào rảnh; không bao giờ phải chờ. */
    boolean run(Runnable work);
}
