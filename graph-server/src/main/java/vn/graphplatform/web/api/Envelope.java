package vn.graphplatform.web.api;

import org.springframework.http.HttpStatus;

/** Khuôn chung của mọi câu trả lời. */
public record Envelope(int status, Object data, String message, String path) {
    public static Envelope ok(Object data) {
        return new Envelope(200, data, "", "");
    }

    public static Envelope error(HttpStatus status, String message, String path) {
        return new Envelope(status.value(), null, message, path);
    }
}
