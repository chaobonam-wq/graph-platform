package vn.graphplatform.execution.session;

/** Câu đang chạy ở chế độ chỉ đọc nhưng lại cần ghi. Khi đó nó được chạy lại từ đầu trong một giao dịch ghi. */
public final class WriteNeeded extends RuntimeException {
    WriteNeeded() {
        super(null, null, false, false);
    }
}
