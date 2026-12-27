package vn.graphplatform.web.api;

import java.util.UUID;
import java.util.regex.Pattern;

/** Mã của một yêu cầu HTTP. Mã nằm trong câu trả lời và trong mọi dòng nhật ký của yêu cầu đó. */
public final class RequestId {
    public static final String HEADER = "X-Request-Id";
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{8,64}");
    private static final int LENGTH = 8;

    private RequestId() {}

    /** Bên gọi đã đặt mã thì dùng mã đó, miễn là viết được vào nhật ký mà không lẫn với phần khác. */
    public static String of(String wanted) {
        return wanted != null && SAFE.matcher(wanted).matches()
                ? wanted
                : UUID.randomUUID().toString().substring(0, LENGTH);
    }
}
