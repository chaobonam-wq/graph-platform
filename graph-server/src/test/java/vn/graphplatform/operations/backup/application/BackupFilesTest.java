package vn.graphplatform.operations.backup.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupFilesTest {
    @TempDir
    Path directory;

    @Test
    @DisplayName("OPS-5: máy phụ khởi động không đụng vào bản sao lưu máy chính đang "
            + "viết; nhận vai máy chính rồi mới dọn file dở")
    void sharedDirectory() throws Exception {
        Path writing = Files.createFile(directory.resolve("dang-viet" + BackupFiles.PARTIAL));
        Path done = Files.createFile(directory.resolve("da-xong.zip"));
        BackupFiles files = new BackupFiles(directory.toString());
        files.createDirectory();
        assertThat(writing).exists();
        files.deletePartial();
        assertThat(writing).doesNotExist();
        assertThat(done).exists();
    }
}
