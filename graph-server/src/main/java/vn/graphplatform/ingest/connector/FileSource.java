package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.check;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Component;
import vn.graphplatform.ingest.format.Format;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.shared.error.DomainException;

/** File người dùng tải lên. Chỉ đọc trong thư mục tải lên, không nhận đường dẫn. */
@Component
public class FileSource implements Source<FileSource.Config> {
    /**
     * @param file mã của file đã tải lên
     * @param fileName tên gốc, chỉ để hiện
     */
    public record Config(String file, String fileName, Format format) {}

    private final UploadStorage uploadStorage;

    FileSource(UploadStorage uploadStorage) {
        this.uploadStorage = uploadStorage;
    }

    @Override
    public Type type() {
        return Type.FILE;
    }

    @Override
    public Class<Config> config() {
        return Config.class;
    }

    @Override
    public void validate(String space, Config config) {
        uploadStorage.file(config.file());
        check(config.format() != null, "Chưa chọn định dạng của file");
        config.format().validate();
    }

    @Override
    public RowReader open(String space, Config config, String password, Part part) {
        Path file = uploadStorage.file(config.file());
        try {
            return config.format()
                    .read(
                            Files.newInputStream(file),
                            Files.size(file),
                            Format.rows(part.from(), 0),
                            Format.rows(part.to(), Long.MAX_VALUE));
        } catch (IOException e) {
            throw DomainException.unreachable("Không đọc được file '%s'", config.fileName());
        }
    }
}
