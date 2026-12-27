package vn.graphplatform.algorithm.olap.engine;

import static vn.graphplatform.shared.error.DomainException.bad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/**
 * Phần bộ nhớ dành cho các thuật toán. Cần bao nhiêu phải xin trước, không đủ thì từ chối ngay, thay vì để cả máy chủ
 * hết bộ nhớ giữa chừng.
 */
@Component
public class AlgorithmMemory {
    private final long total;
    private long taken;

    /** @param size bỏ trống thì lấy một nửa bộ nhớ của Java */
    public AlgorithmMemory(@Value("${graph.algorithm.memory:}") DataSize size) {
        this.total = size == null ? Runtime.getRuntime().maxMemory() / 2 : size.toBytes();
    }

    public synchronized void take(long bytes) {
        if (bytes > total - taken) {
            throw bad(
                    "Thuật toán cần khoảng %d MB bộ nhớ nhưng chỉ còn %d MB. Hãy lọc bớt đỉnh, cạnh, hoặc "
                            + "tăng graph.algorithm.memory",
                    megabytes(bytes), megabytes(total - taken));
        }
        taken += bytes;
    }

    public synchronized void giveBack(long bytes) {
        taken -= bytes;
    }

    private static long megabytes(long bytes) {
        return Math.ceilDiv(bytes, 1L << 20);
    }
}
