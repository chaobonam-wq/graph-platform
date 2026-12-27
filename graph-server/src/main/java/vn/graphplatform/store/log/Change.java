package vn.graphplatform.store.log;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt. */
public sealed interface Change {
    /** Tạo một kho mới, còn trống. */
    record Create(String store) implements Change {}

    /** Chép cả một kho thành kho khác, dùng khi nhân bản đồ thị. */
    record Copy(String from, String to) implements Change {}

    /** Xóa hẳn một kho. */
    record Delete(String store) implements Change {}

    /** @param batches những gói ghi của RocksDB, được ghi hết hoặc không gói nào */
    record Write(String store, List<byte[]> batches) implements Change {}

    /** Không đổi gì, chỉ để máy nào thiếu một trong những kho này thì tự biết mà chép lại. */
    record Check(List<String> stores) implements Change {}

    /** Ghi thành byte: một số cho biết loại, rồi tới từng phần, phần nào cũng có độ dài đứng trước. */
    default byte[] toBytes() {
        return switch (this) {
            case Create(String store) -> join(1, List.of(bytes(store)));
            case Copy(String from, String to) -> join(2, List.of(bytes(from), bytes(to)));
            case Delete(String store) -> join(3, List.of(bytes(store)));
            case Write(String store, List<byte[]> batches) -> {
                List<byte[]> fields = new ArrayList<>(List.of(bytes(store)));
                fields.addAll(batches);
                yield join(4, fields);
            }
            case Check(List<String> stores) ->
                join(5, stores.stream().map(Change::bytes).toList());
        };
    }

    static Change of(ByteBuffer in) {
        int kind = in.get();
        List<byte[]> fields = new ArrayList<>();
        while (in.hasRemaining()) {
            byte[] field = new byte[in.getInt()];
            in.get(field);
            fields.add(field);
        }
        return switch (kind) {
            case 1 -> new Create(text(fields.getFirst()));
            case 2 -> new Copy(text(fields.getFirst()), text(fields.get(1)));
            case 3 -> new Delete(text(fields.getFirst()));
            case 4 -> new Write(text(fields.getFirst()), fields.subList(1, fields.size()));
            case 5 -> new Check(fields.stream().map(Change::text).toList());
            default -> throw new IllegalArgumentException("Không hiểu loại thay đổi " + kind + " trong nhật ký");
        };
    }

    private static byte[] join(int kind, List<byte[]> fields) {
        ByteBuffer out = ByteBuffer.allocate(Math.toIntExact(
                1 + fields.stream().mapToLong(field -> 4L + field.length).sum()));
        out.put((byte) kind);
        fields.forEach(field -> out.putInt(field.length).put(field));
        return out.array();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
