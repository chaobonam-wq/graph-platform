package vn.graphplatform.execution.api;

import java.time.LocalDateTime;
import java.util.List;

/** Những việc đang chạy trên các đồ thị. */
public interface RunningWork {
    /**
     * @param background chạy ở nền, tức là một tác vụ
     * @param reads đã đọc bao nhiêu đỉnh và cạnh, con số có thể trễ một chút
     */
    record Running(
            long id,
            String username,
            String space,
            String graph,
            String content,
            boolean background,
            LocalDateTime startedAt,
            long milliseconds,
            long reads) {}

    /** Chạy lâu nhất đứng trước. */
    List<Running> list();

    void stop(long id);
}
