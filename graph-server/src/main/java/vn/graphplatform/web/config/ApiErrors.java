package vn.graphplatform.web.config;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import vn.graphplatform.shared.error.CodedError;
import vn.graphplatform.shared.runtime.LogTrace;
import vn.graphplatform.web.api.ErrorAnswers;
import vn.graphplatform.web.api.ErrorStatus;

/** Đổi lỗi thành câu trả lời. Lỗi không lường trước thì ghi chi tiết vào nhật ký, không trả ra ngoài. */
@RestControllerAdvice
class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler
    ResponseEntity<Object> handle(Exception error, HttpServletRequest request) {
        return switch (error) {
            case CodedError e -> answer(ErrorStatus.of(e.code()), e.getMessage(), request);
            case MethodArgumentNotValidException e ->
                answer(HttpStatus.BAD_REQUEST, e.getAllErrors().getFirst().getDefaultMessage(), request);
            case HttpMessageNotReadableException e ->
                answer(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không đọc được", request);
            case MaxUploadSizeExceededException e -> answer(HttpStatus.CONTENT_TOO_LARGE, "File quá lớn", request);
            case DuplicateKeyException e -> answer(HttpStatus.CONFLICT, "Tên này đã có", request);
            case AccessDeniedException e -> answer(HttpStatus.FORBIDDEN, "Bạn không có quyền làm việc này", request);
            case ErrorResponse e ->
                answer(HttpStatus.valueOf(e.getStatusCode().value()), "Yêu cầu không hợp lệ", request);
            default -> unexpected(error, request);
        };
    }

    private ResponseEntity<Object> unexpected(Exception error, HttpServletRequest request) {
        LOG.error("Lỗi khi xử lý {} {}", request.getMethod(), request.getRequestURI(), error);
        return answer(HttpStatus.INTERNAL_SERVER_ERROR, LogTrace.failureMessage(), request);
    }

    private ResponseEntity<Object> answer(HttpStatus status, String message, HttpServletRequest request) {
        return ErrorAnswers.of(status, message, request);
    }
}
