package vn.graphplatform.ai.gateway.integration;

import static vn.graphplatform.shared.error.DomainException.busy;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import java.io.InterruptedIOException;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import vn.graphplatform.ai.gateway.domain.ModelSetting;

/** Đổi lỗi của dịch vụ AI thành câu người dùng hiểu được. */
final class ModelErrors {
    private static final int LONGEST = 300;
    /** Mỗi dịch vụ báo việc này bằng một câu khác nhau. */
    private static final Pattern TOO_LONG = Pattern.compile(
            "(?i)context (length|window|size)|(prompt|input) is too (long|large)|maximum context|too many tokens");

    private ModelErrors() {}

    /** Lỗi có thể do dịch vụ này không hiểu những tùy chọn thêm, như bắt mô hình viết đúng mẫu. */
    static boolean unsupported(RuntimeException error) {
        int status = causes(error)
                .mapToInt(ModelErrors::status)
                .filter(code -> code > 0)
                .findFirst()
                .orElse(0);
        return status == 400 || status == 422 || status == 501;
    }

    static RuntimeException explain(RuntimeException error, ModelSetting setting) {
        for (Throwable cause : causes(error).toList()) {
            int status = status(cause);
            if (status > 0) {
                return refused(status, cause.getMessage(), setting);
            }
            if (cause instanceof OpenAIIoException || cause instanceof AnthropicIoException) {
                boolean late = causes(cause).anyMatch(InterruptedIOException.class::isInstance);
                return late
                        ? unreachable("Mô hình '%s' trả lời quá lâu nên đã dừng chờ", setting.model())
                        : unreachable("Không nối được tới dịch vụ AI ở %s", setting.baseUrl());
            }
            if (cause instanceof OpenAIException || cause instanceof AnthropicException) {
                return unreachable(
                        "Không hiểu câu trả lời của dịch vụ AI ở %s, hãy kiểm tra lại địa chỉ", setting.baseUrl());
            }
        }
        return error;
    }

    /** Mã 401 và 403 không được trả nguyên ra ngoài: giao diện sẽ tưởng chính người dùng bị hết phiên. */
    private static RuntimeException refused(int status, String message, ModelSetting setting) {
        return switch (status) {
            // Không kèm lời của dịch vụ, vì trong đó có thể có một phần của khóa.
            case 401, 403 -> unreachable("Dịch vụ AI không nhận khóa, quản trị viên cần kiểm tra lại khóa");
            case 404 ->
                unreachable(
                        "Dịch vụ AI ở %s không có mô hình '%s', hoặc địa chỉ chưa đúng",
                        setting.baseUrl(), setting.model());
            case 429 -> busy("Dịch vụ AI đang nhận quá nhiều yêu cầu hoặc đã hết hạn mức, hãy thử lại sau");
            case 400, 413, 422 ->
                TOO_LONG.matcher(String.valueOf(message)).find()
                        ? unreachable(
                                "Câu hỏi cùng dữ liệu kèm theo dài quá sức đọc của mô hình '%s'. Hãy hỏi "
                                        + "hẹp hơn, hoặc nhờ quản trị viên chọn mô hình đọc được nhiều hơn",
                                setting.model())
                        : unreachable("Dịch vụ AI từ chối yêu cầu: %s", shorten(message));
            default -> unreachable("Dịch vụ AI đang gặp lỗi (mã %d), hãy thử lại sau", status);
        };
    }

    private static String shorten(String message) {
        String text = String.valueOf(message)
                .replaceFirst("^\\d{3}: ", "")
                .replaceAll("\\s+", " ")
                .strip();
        return text.length() <= LONGEST ? text : text.substring(0, LONGEST) + "…";
    }

    private static int status(Throwable error) {
        return switch (error) {
            case OpenAIServiceException e -> e.statusCode();
            case AnthropicServiceException e -> e.statusCode();
            default -> 0;
        };
    }

    private static Stream<Throwable> causes(Throwable error) {
        return Stream.iterate(error, cause -> cause != null, Throwable::getCause);
    }
}
