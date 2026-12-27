package vn.graphplatform.store.bytes;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Viết dữ liệu thành byte. So sánh từng byte của hai kết quả cũng chính là so sánh giá trị bên trong, nhờ vậy quét
 * một khoảng khóa là quét một khoảng giá trị.
 */
public final class ByteWriter {
    static final byte NONE = 0;
    static final byte BOOLEAN = 1;
    static final byte BYTE = 2;
    static final byte INT = 3;
    static final byte LONG = 4;
    static final byte FLOAT = 5;
    static final byte DOUBLE = 6;
    static final byte DATE = 7;
    static final byte TEXT = 8;
    static final byte ID = 9;
    static final byte BINARY = 10;
    static final byte LIST = 11;

    private byte[] buffer = new byte[64];
    private int size;

    public ByteWriter raw(byte... bytes) {
        room(bytes.length);
        System.arraycopy(bytes, 0, buffer, size, bytes.length);
        size += bytes.length;
        return this;
    }

    /** Số không âm, 4 byte: ID của schema hoặc số lượng. */
    public ByteWriter number(long value) {
        room(4);
        ByteBuffer.wrap(buffer).putInt(size, Math.toIntExact(value));
        size += 4;
        return this;
    }

    /** Số 8 byte, số âm đứng trước số dương. */
    public ByteWriter whole(long value) {
        // Đảo bit dấu, nếu không số âm sẽ đứng sau số dương khi so sánh theo byte.
        return bits(value ^ Long.MIN_VALUE);
    }

    /** Giá trị kèm kiểu của nó. null được viết thành một dấu riêng, đứng trước mọi giá trị. */
    public ByteWriter value(Object value) {
        return switch (value) {
            case null -> raw(NONE);
            case Boolean b -> raw(BOOLEAN, (byte) (b ? 1 : 0));
            case Byte n -> raw(BYTE).whole(n);
            case Integer n -> raw(INT).whole(n);
            case Long n -> raw(LONG).whole(n);
            case Float n -> raw(FLOAT).real(n);
            case Double n -> raw(DOUBLE).real(n);
            case LocalDateTime time ->
                raw(DATE).whole(time.toInstant(ZoneOffset.UTC).toEpochMilli());
            case String text -> raw(TEXT).text(text);
            case UUID id -> raw(ID).bits(id.getMostSignificantBits()).bits(id.getLeastSignificantBits());
            case byte[] bytes -> raw(BINARY).number(bytes.length).raw(bytes);
            case List<?> items -> {
                raw(LIST).number(items.size());
                items.forEach(this::value);
                yield this;
            }
            default ->
                throw new IllegalArgumentException(
                        "Không lưu được kiểu " + value.getClass().getName());
        };
    }

    public byte[] bytes() {
        return Arrays.copyOf(buffer, size);
    }

    private ByteWriter real(double value) {
        long bits = Double.doubleToLongBits(value + 0.0);
        // Số dương chỉ đảo bit dấu; số âm đảo hết để số âm lớn hơn đứng sau.
        return bits(bits < 0 ? ~bits : bits ^ Long.MIN_VALUE);
    }

    private ByteWriter bits(long bits) {
        room(8);
        ByteBuffer.wrap(buffer).putLong(size, bits);
        size += 8;
        return this;
    }

    /** Kết thúc bằng byte 0, nên chuỗi ngắn đứng trước chuỗi dài hơn. Byte 0 nằm trong chuỗi được viết thành 0, 255. */
    private ByteWriter text(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        room(2 * bytes.length + 1);
        for (byte b : bytes) {
            buffer[size++] = b;
            if (b == 0) {
                buffer[size++] = (byte) 0xFF;
            }
        }
        buffer[size++] = 0;
        return this;
    }

    /** Bảo đảm còn đủ chỗ. Có thể thay {@link #buffer} bằng mảng khác, nên phải gọi trước khi dùng tới nó. */
    private void room(int length) {
        if (size + length > buffer.length) {
            buffer = Arrays.copyOf(buffer, Math.max(buffer.length * 2, size + length));
        }
    }
}
