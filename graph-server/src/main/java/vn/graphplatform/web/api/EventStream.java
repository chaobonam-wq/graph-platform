package vn.graphplatform.web.api;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.graphplatform.shared.error.CodedError;
import vn.graphplatform.shared.runtime.LogTrace;

/**
 * Câu trả lời gửi dần từng phần (Server-Sent Events), cho những việc lâu mà người dùng muốn thấy kết quả hiện ra từ từ.
 * Mỗi phần là một dòng JSON có {@code type}. Việc hỏng giữa chừng thì phần cuối có {@code type} là {@code error}, vì
 * lúc đó mã HTTP đã gửi đi rồi.
 */
public final class EventStream {
    private static final Logger LOG = LoggerFactory.getLogger(EventStream.class);

    /** Người dùng đã đóng trang hoặc bấm dừng. */
    public static final class Gone extends RuntimeException {
        private Gone(Throwable cause) {
            super("Người dùng không còn chờ câu trả lời", cause);
        }
    }

    private final SseEmitter emitter;
    private final long start = System.nanoTime();

    private EventStream(SseEmitter emitter) {
        this.emitter = emitter;
    }

    /**
     * Trả lời ngay, rồi làm việc trên một luồng riêng.
     *
     * @param work nhận chỗ để gửi từng phần và trả về việc cần làm; bên gọi tự lo để việc đó vẫn là của đúng người đang
     *     hỏi
     */
    public static ResponseEntity<SseEmitter> open(Duration limit, Function<EventStream, Callable<?>> work) {
        SseEmitter emitter = new SseEmitter(limit.toMillis());
        EventStream out = new EventStream(emitter);
        Callable<?> prepared = work.apply(out);
        Thread.ofVirtual().name("event-stream").start(() -> out.run(prepared));
        // Nginx mặc định gom cả câu trả lời rồi mới gửi, dòng X-Accel-Buffering bảo nó đừng làm vậy.
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    private void run(Callable<?> work) {
        try {
            work.call();
        } catch (Gone e) {
            // Không còn ai để báo.
        } catch (Exception e) {
            fail(e);
        } finally {
            emitter.complete();
        }
    }

    private void fail(Exception error) {
        HttpStatus status =
                error instanceof CodedError known ? ErrorStatus.of(known.code()) : HttpStatus.INTERNAL_SERVER_ERROR;
        if (!(error instanceof CodedError)) {
            LOG.error("Lỗi khi đang gửi dần câu trả lời", error);
        }
        try {
            send(
                    "error",
                    Map.of(
                            "status",
                            status.value(),
                            "message",
                            error instanceof CodedError ? error.getMessage() : LogTrace.failureMessage(),
                            "duration_ms",
                            elapsed()));
        } catch (Gone e) {
            // Không còn ai để báo.
        }
    }

    /** Gửi một phần. Người dùng đã bỏ đi thì ném {@link Gone} để việc dừng lại. */
    public void send(String type, Map<String, ?> content) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", type);
        event.putAll(content);
        try {
            emitter.send(event, MediaType.APPLICATION_JSON);
        } catch (IOException | IllegalStateException e) {
            throw new Gone(e);
        }
    }

    /** Số mili giây từ lúc bắt đầu. */
    public long elapsed() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}
