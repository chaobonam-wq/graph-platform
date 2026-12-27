package vn.graphplatform.ingest.format;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.zip.GZIPInputStream;

/** Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm. File nén gzip thì tự giải nén. */
public final class TextInput implements AutoCloseable {
    /** Một ô hay một dòng dài hơn thế này gần như chắc chắn là file sai định dạng. */
    public static final int LONGEST = 1_000_000;

    private static final class Counting extends FilterInputStream {
        private long count;

        Counting(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value >= 0) {
                count++;
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int size = super.read(buffer, offset, length);
            if (size > 0) {
                count += size;
            }
            return size;
        }
    }

    private final Counting counted;
    private final long size;
    private final Charset charset;
    private final Reader reader;
    private char[] buffer = new char[1 << 16];
    private int at;
    private int end;
    private long line = 1;

    /** @param size kích thước file, để biết đã đọc được bao nhiêu phần */
    TextInput(InputStream in, long size, Charset charset) {
        this.counted = new Counting(in);
        this.size = size;
        this.charset = charset;
        try {
            BufferedInputStream start = new BufferedInputStream(counted, 1 << 16);
            start.mark(2);
            boolean gzip = start.read() == 0x1f && start.read() == 0x8b;
            start.reset();
            // Gặp byte sai bảng mã thì báo lỗi, chứ không lẳng lặng thay bằng dấu hỏi.
            reader = new InputStreamReader(
                    gzip ? new GZIPInputStream(start, 1 << 16) : start,
                    charset.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT));
        } catch (IOException e) {
            close();
            throw unreachable("Không đọc được file: %s", e.getMessage());
        }
        if (peek() == '\uFEFF') {
            at++;
        }
    }

    /** Chữ sắp đọc, -1 là hết file. */
    int peek() {
        return at < end || fill(1) ? buffer[at] : -1;
    }

    int next() {
        int c = peek();
        if (c >= 0) {
            at++;
        }
        if (c == '\n') {
            line++;
        }
        return c;
    }

    /** Những chữ sắp đọc có đúng là {@code text} không. */
    boolean at(String text) {
        if (peek() != text.charAt(0)) {
            return false;
        }
        if (text.length() == 1) {
            return true;
        }
        if (end - at < text.length() && !fill(text.length())) {
            return false;
        }
        for (int i = 1; i < text.length(); i++) {
            if (buffer[at + i] != text.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    void skip(int count) {
        at += count;
    }

    /** Một dòng, không gồm dấu xuống dòng. Null là hết file. */
    String nextLine() {
        if (peek() < 0) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        for (int c; (c = next()) >= 0 && c != '\n'; ) {
            if (text.length() == LONGEST) {
                throw bad("Dòng %d dài quá %,d chữ, file này có thể không đúng định dạng đã chọn", line, LONGEST);
            }
            text.append((char) c);
        }
        int last = text.length() - 1;
        if (last >= 0 && text.charAt(last) == '\r') {
            text.setLength(last);
        }
        return text.toString();
    }

    long line() {
        return line;
    }

    int percent() {
        return size <= 0 ? 0 : (int) Math.min(100, counted.count * 100 / size);
    }

    /** Phần chưa đọc, cho trình đọc JSON. */
    Reader rest() {
        return new Reader() {
            @Override
            public int read(char[] target, int offset, int length) {
                if (peek() < 0) {
                    return -1;
                }
                int count = Math.min(length, end - at);
                System.arraycopy(buffer, at, target, offset, count);
                at += count;
                return count;
            }

            @Override
            public void close() {
                TextInput.this.close();
            }
        };
    }

    /** Đọc thêm cho tới khi có ít nhất {@code wanted} chữ chờ sẵn. Trả về false nếu file không còn đủ. */
    private boolean fill(int wanted) {
        System.arraycopy(buffer, at, buffer, 0, end - at);
        end -= at;
        at = 0;
        try {
            while (end < wanted) {
                int size = reader.read(buffer, end, buffer.length - end);
                if (size < 0) {
                    return false;
                }
                end += size;
            }
            return true;
        } catch (CharacterCodingException e) {
            throw bad(
                    "Sau dòng %d có chữ không đọc được bằng bảng mã %s, hãy chọn đúng bảng mã của file",
                    line, charset.name());
        } catch (IOException e) {
            throw unreachable("Đọc file bị gián đoạn: %s", e.getMessage());
        }
    }

    @Override
    public void close() {
        try {
            counted.close();
        } catch (IOException e) {
            // Đã đọc xong hoặc đã có lỗi khác, không còn gì để làm.
        }
    }
}
