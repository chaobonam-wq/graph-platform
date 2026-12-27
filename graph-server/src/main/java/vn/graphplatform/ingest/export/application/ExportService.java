package vn.graphplatform.ingest.export.application;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import vn.graphplatform.ingest.connector.GraphSource;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.format.CsvWriter;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;

/** Xuất mọi đỉnh hoặc mọi cạnh của một loại ra CSV. File này nhập lại được. */
@Service
public class ExportService {
    private final GraphSource source;

    ExportService(GraphSource source) {
        this.source = source;
    }

    /** Mở để đọc, chỉ gồm những gì người gọi được xem. Thiếu quyền hay sai tên thì báo lỗi ngay ở đây. */
    public RowReader open(String space, String graph, boolean edges, String label) {
        return source.open(space, new GraphSource.Config(graph, edges, label), null, Part.all("export"));
    }

    /** @return số dòng đã ghi, không kể dòng tên cột */
    public long write(RowReader reader, OutputStream out) throws IOException {
        Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        writer.write(CsvWriter.BOM + CsvWriter.line(reader.columns()));
        long written = 0;
        for (SourceRow row; (row = reader.next()) != null; written++) {
            List<Object> cells = new ArrayList<>();
            for (String column : reader.columns()) {
                cells.add(row.values().get(column));
            }
            writer.write(CsvWriter.line(cells));
        }
        writer.flush();
        return written;
    }
}
