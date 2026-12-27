package vn.graphplatform.cluster.web;

import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;

/**
 * Nội dung của một yêu cầu đang được chuyển đi. Đoạn đầu được đọc ra trước: yêu cầu nhỏ thì nằm trọn trong đó, nên gửi
 * lại sang máy khác được.
 */
final class ForwardedBody {
    private static final int SMALL = 1 << 20;

    private final byte[] start;
    /** Phần còn lại, chỉ đọc được một lần. Null là {@code start} đã đủ. */
    private final InputStream rest;

    private final long length;
    private volatile boolean restUsed;

    private ForwardedBody(byte[] start, InputStream rest, long length) {
        this.start = start;
        this.rest = rest;
        this.length = length;
    }

    static ForwardedBody of(HttpServletRequest request) throws IOException {
        long length = request.getContentLengthLong();
        if (length == 0 || length < 0 && request.getHeader("Transfer-Encoding") == null) {
            return new ForwardedBody(new byte[0], null, 0);
        }
        InputStream in = request.getInputStream();
        byte[] start = in.readNBytes(SMALL);
        return new ForwardedBody(start, start.length < SMALL ? null : in, length);
    }

    boolean canSend() {
        return !restUsed;
    }

    BodyPublisher publisher() {
        if (rest == null) {
            return start.length == 0 ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(start);
        }
        BodyPublisher stream = BodyPublishers.ofInputStream(() -> {
            restUsed = true;
            return new SequenceInputStream(new ByteArrayInputStream(start), rest);
        });
        return length < 0 ? stream : BodyPublishers.fromPublisher(stream, length);
    }
}
