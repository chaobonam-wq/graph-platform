package vn.graphplatform.web.api;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Viết một lỗi thành câu trả lời theo khuôn chung {@link Envelope}. */
public final class ErrorAnswers {
    private ErrorAnswers() {}

    public static ResponseEntity<Object> of(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(Envelope.error(status, message, request.getRequestURI()));
    }
}
