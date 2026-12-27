package vn.graphplatform.ingest.load;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Nơi cất các {@link ErrorFile}, mỗi lần chạy có một file. */
@Component
public class ErrorFiles {
    private final Path directory;

    ErrorFiles(@Value("${graph.ingest.directory:./data/ingest}") Path root) throws IOException {
        this.directory =
                Files.createDirectories(root.toAbsolutePath().normalize().resolve("errors"));
    }

    public Path of(long run) {
        return directory.resolve(run + ".csv");
    }

    public void delete(long run) {
        try {
            Files.deleteIfExists(of(run));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
