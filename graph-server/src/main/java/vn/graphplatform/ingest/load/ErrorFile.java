package vn.graphplatform.ingest.load;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import vn.graphplatform.ingest.format.CsvWriter;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.format.Format.Kind;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;

/**
 * Những dòng không nhập được của một lần chạy, kèm lý do. Là file CSV có đủ các cột của nguồn, nên sửa ngay trong đó
 * rồi nhập lại được. Kích thước file nằm trong chỗ đánh dấu ở đồ thị, vì vậy chạy lại một đợt không làm một dòng xuất
 * hiện hai lần.
 */
public final class ErrorFile implements AutoCloseable {
    public static final String PLACE = "~dòng";
    public static final String PROBLEM = "~lỗi";
    private static final Format FORMAT = new Format(Kind.CSV, null, null, true, true, null);

    private final Path path;
    private final List<String> columns;
    private FileChannel channel;

    /** @param columns các cột của nguồn, null nếu mỗi dòng có những cột khác nhau */
    ErrorFile(Path path, List<String> columns) {
        this.path = path;
        this.columns = columns;
    }

    /** Bỏ mọi thứ từ vị trí này trở đi. */
    static void cut(Path path, long size) {
        try {
            if (size == 0) {
                Files.deleteIfExists(path);
            } else if (Files.exists(path)) {
                try (FileChannel file = FileChannel.open(path, StandardOpenOption.WRITE)) {
                    file.truncate(size);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Viết tiếp từ vị trí này, bỏ mọi thứ đang có phía sau. Trả về kích thước mới. Gọi lại với cùng dữ liệu thì ra cùng
     * một file.
     */
    long write(long at, List<SourceRow> rows) {
        if (rows.isEmpty()) {
            return at;
        }
        StringBuilder text = new StringBuilder();
        if (at == 0) {
            text.append(CsvWriter.BOM)
                    .append(CsvWriter.line(line(PLACE, PROBLEM, columns == null ? List.of(SourceRow.RAW) : columns)));
        }
        for (SourceRow sourceRow : rows) {
            text.append(CsvWriter.line(line(sourceRow.place(), sourceRow.problem(), cells(sourceRow))));
        }
        ByteBuffer bytes = ByteBuffer.wrap(text.toString().getBytes(StandardCharsets.UTF_8));
        try {
            if (channel == null) {
                channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            }
            channel.truncate(at);
            channel.position(at);
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            return channel.position();
        } catch (IOException e) {
            throw new UncheckedIOException("Không ghi được file các dòng hỏng", e);
        }
    }

    private List<Object> cells(SourceRow sourceRow) {
        if (columns != null) {
            return columns.stream().map(sourceRow.values()::get).toList();
        }
        return List.of(
                sourceRow.values().containsKey(SourceRow.RAW)
                        ? sourceRow.values().get(SourceRow.RAW)
                        : SourceRow.text(sourceRow.values()));
    }

    private static List<Object> line(String place, String problem, List<?> cells) {
        List<Object> line = new ArrayList<>(List.of(place, problem));
        line.addAll(cells);
        return line;
    }

    /** Đọc {@code limit} dòng đầu. */
    public static List<SourceRow> read(Path path, long limit) {
        if (!Files.exists(path)) {
            return List.of();
        }
        List<SourceRow> rows = new ArrayList<>();
        try (RowReader reader = FORMAT.read(Files.newInputStream(path), 0, 0, limit)) {
            for (SourceRow sourceRow; (sourceRow = reader.next()) != null; ) {
                rows.add(sourceRow);
            }
            return rows;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Chỗ của những dòng đã hỏng. */
    static Set<String> places(Path path) {
        Set<String> places = new HashSet<>();
        for (SourceRow sourceRow : read(path, Long.MAX_VALUE)) {
            places.add((String) sourceRow.values().get(PLACE));
        }
        return places;
    }

    @Override
    public void close() {
        try {
            if (channel != null) {
                channel.close();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
