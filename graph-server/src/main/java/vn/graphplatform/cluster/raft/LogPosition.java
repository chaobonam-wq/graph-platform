package vn.graphplatform.cluster.raft;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.apache.ratis.server.protocol.TermIndex;

/**
 * Các kho đã có mọi thay đổi tới đâu trong nhật ký chung.
 *
 * @param time đồng hồ của máy chính lúc gửi thay đổi đó
 */
record LogPosition(long term, long index, long time) {
    TermIndex toTermIndex() {
        return TermIndex.valueOf(term, index);
    }

    @Override
    public String toString() {
        return term + " " + index + " " + time;
    }

    static LogPosition parse(String line) {
        String[] parts = line.strip().split(" ");
        return new LogPosition(Long.parseLong(parts[0]), Long.parseLong(parts[1]), Long.parseLong(parts[2]));
    }

    /** Ghi ra file khác rồi mới đổi chỗ, để không bao giờ có một file dở dang mang tên này. */
    static void write(Path file, List<String> lines) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        try (FileChannel out = FileChannel.open(
                fresh, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            out.write(ByteBuffer.wrap(String.join("\n", lines).getBytes(StandardCharsets.UTF_8)));
            out.force(true);
        }
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
