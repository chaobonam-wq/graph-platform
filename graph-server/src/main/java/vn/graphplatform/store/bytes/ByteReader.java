package vn.graphplatform.store.bytes;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import vn.graphplatform.store.error.StoreException;

/** Đọc lại những gì {@link ByteWriter} đã viết, theo đúng thứ tự đã viết. */
public final class ByteReader {
    private final ByteBuffer in;

    public ByteReader(byte[] bytes, int from) {
        this.in = ByteBuffer.wrap(bytes, from, bytes.length - from);
    }

    public ByteReader(byte[] bytes) {
        this(bytes, 0);
    }

    public boolean more() {
        return in.hasRemaining();
    }

    /** Một byte để nguyên. */
    public byte raw() {
        return in.get();
    }

    public long number() {
        return in.getInt();
    }

    public long whole() {
        return in.getLong() ^ Long.MIN_VALUE;
    }

    /** Phần còn lại, chưa đọc. */
    public byte[] rest() {
        byte[] rest = new byte[in.remaining()];
        in.get(rest);
        return rest;
    }

    public Object value() {
        byte type = in.get();
        return switch (type) {
            case ByteWriter.NONE -> null;
            case ByteWriter.BOOLEAN -> in.get() == 1;
            case ByteWriter.BYTE -> (byte) whole();
            case ByteWriter.INT -> (int) whole();
            case ByteWriter.LONG -> whole();
            case ByteWriter.FLOAT -> (float) real();
            case ByteWriter.DOUBLE -> real();
            case ByteWriter.DATE -> LocalDateTime.ofInstant(Instant.ofEpochMilli(whole()), ZoneOffset.UTC);
            case ByteWriter.TEXT -> text();
            case ByteWriter.ID -> new UUID(in.getLong(), in.getLong());
            case ByteWriter.BINARY -> {
                byte[] bytes = new byte[in.getInt()];
                in.get(bytes);
                yield bytes;
            }
            case ByteWriter.LIST -> {
                int count = in.getInt();
                List<Object> items = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    items.add(value());
                }
                yield items;
            }
            default -> throw new StoreException("Dữ liệu hỏng: không có kiểu " + type, null);
        };
    }

    private double real() {
        long bits = in.getLong();
        return Double.longBitsToDouble(bits < 0 ? bits ^ Long.MIN_VALUE : ~bits);
    }

    private String text() {
        byte[] all = in.array();
        int start = in.arrayOffset() + in.position();
        int end = start;
        boolean escaped = false;
        while (all[end] != 0 || end + 1 < all.length && all[end + 1] == (byte) 0xFF) {
            escaped |= all[end] == 0;
            end += all[end] == 0 ? 2 : 1;
        }
        in.position(in.position() + end - start + 1);
        if (!escaped) {
            return new String(all, start, end - start, StandardCharsets.UTF_8);
        }
        byte[] plain = new byte[end - start];
        int size = 0;
        for (int i = start; i < end; i++) {
            plain[size++] = all[i];
            if (all[i] == 0) {
                i++;
            }
        }
        return new String(plain, 0, size, StandardCharsets.UTF_8);
    }
}
