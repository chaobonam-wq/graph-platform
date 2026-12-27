package vn.graphplatform.ingest.datasource.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import vn.graphplatform.ingest.connector.UploadStorage;
import vn.graphplatform.ingest.format.ExcelFile;
import vn.graphplatform.ingest.format.Format;

/** Nhận file người dùng tải lên và đoán cách đọc nó. */
@Service
public class UploadService {
    /**
     * Một file đã cất.
     *
     * @param sheet trang tính đã lấy, null nếu không phải file Excel
     */
    public record Received(String file, String fileName, long size, Format format, ExcelFile.Taken sheet) {}

    private static final int GUESSED_FROM = 1 << 16;

    private final UploadStorage uploadStorage;

    UploadService(UploadStorage uploadStorage) {
        this.uploadStorage = uploadStorage;
    }

    /** File không đọc được thì từ chối và xóa ngay. */
    public Received receive(String name, InputStream in) throws IOException {
        String id = uploadStorage.receive(in);
        try {
            Path file = uploadStorage.file(id);
            byte[] start = start(file);
            return ExcelFile.is(start)
                    ? new Received(id, name, Files.size(file), Format.OWN_CSV, convert(file))
                    : text(id, name, start);
        } catch (IOException | RuntimeException e) {
            uploadStorage.delete(id);
            throw e;
        }
    }

    /** Mọi bảng có trong file: mỗi trang tính của file Excel là một bảng, file khác là đúng một bảng. */
    public List<Received> receiveTables(String name, InputStream in) throws IOException {
        String id = uploadStorage.receive(in);
        List<Received> tables = new ArrayList<>();
        try {
            Path file = uploadStorage.file(id);
            byte[] start = start(file);
            if (!ExcelFile.is(start)) {
                return List.of(text(id, name, start));
            }
            Path csv = file.resolveSibling(file.getFileName() + ".csv");
            try {
                ExcelFile.eachSheet(file, csv, sheet -> {
                    try (InputStream table = Files.newInputStream(csv)) {
                        tables.add(new Received(
                                uploadStorage.receive(table), sheet, Files.size(csv), Format.OWN_CSV, null));
                    }
                });
            } finally {
                Files.deleteIfExists(csv);
            }
            uploadStorage.delete(id);
            return tables;
        } catch (IOException | RuntimeException e) {
            uploadStorage.delete(id);
            tables.forEach(table -> uploadStorage.delete(table.file()));
            throw e;
        }
    }

    private Received text(String id, String name, byte[] start) throws IOException {
        check(
                !ExcelFile.isOld(start),
                "File này là kiểu Excel cũ (.xls) hoặc có đặt mật khẩu. Hãy mở nó trong Excel, bỏ mật khẩu nếu có, "
                        + "rồi chọn Lưu thành (Save As), kiểu 'Excel Workbook (.xlsx)'");
        check(Format.isText(start), "File này không phải một bảng dữ liệu. Ở đây nhận file Excel (.xlsx), CSV và JSON");
        return new Received(id, name, Files.size(uploadStorage.file(id)), Format.guess(name, start), null);
    }

    private static ExcelFile.Taken convert(Path file) throws IOException {
        Path csv = file.resolveSibling(file.getFileName() + ".csv");
        try {
            ExcelFile.Taken sheet = ExcelFile.toCsv(file, csv);
            Files.move(csv, file, StandardCopyOption.REPLACE_EXISTING);
            return sheet;
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static byte[] start(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return in.readNBytes(GUESSED_FROM);
        }
    }
}
