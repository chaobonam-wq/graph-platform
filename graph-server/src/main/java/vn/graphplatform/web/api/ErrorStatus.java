package vn.graphplatform.web.api;

import org.springframework.http.HttpStatus;
import vn.graphplatform.shared.error.ErrorCode;

/** Chỗ duy nhất đổi loại lỗi thành mã HTTP. */
public final class ErrorStatus {
    private ErrorStatus() {}

    public static HttpStatus of(ErrorCode code) {
        return switch (code) {
            case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case ACCESS_DENIED -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case BUSY -> HttpStatus.TOO_MANY_REQUESTS;
            case UPSTREAM_FAILED -> HttpStatus.BAD_GATEWAY;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }
}
