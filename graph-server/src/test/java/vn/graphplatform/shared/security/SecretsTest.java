package vn.graphplatform.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.graphplatform.shared.error.DomainException;

class SecretsTest {
    /** Khóa giả, chỉ dùng trong kiểm thử. */
    private static final String KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

    private static final String LOCKED_BY_AN_OLDER_VERSION =
            "e4zH/xZg9LxdmKinPmIUh+ddMYs5GKDcpym6rH/AccXa3U6aLn5hq1SPoIHuvFge8Gk=";

    @TempDir
    Path directory;

    @Test
    @DisplayName("Mỗi lần khóa ra một chữ khác nhau, mở ra vẫn đúng, và đọc được cả bí mật khóa từ bản trước")
    void locksAndOpens() throws IOException {
        Secrets secrets = new Secrets(KEY, "");
        String locked = secrets.lock("bí mật");
        assertThat(secrets.lock("bí mật")).isNotEqualTo(locked);
        assertThat(secrets.open(locked)).isEqualTo("bí mật");
        assertThat(secrets.open(LOCKED_BY_AN_OLDER_VERSION)).isEqualTo("mật khẩu thử");
    }

    @Test
    @DisplayName("Chưa có khóa thì tự sinh một lần rồi cất vào file; khóa khác thì không mở được")
    void makesItsOwnKeyOnce() throws IOException {
        Path file = directory.resolve("data/secret.key");
        String locked = new Secrets("", file.toString()).lock("bí mật");
        assertThat(new Secrets("", file.toString()).open(locked)).isEqualTo("bí mật");
        assertThat(Files.readString(file)).hasSize(KEY.length());
        assertThatThrownBy(() -> new Secrets(KEY, "").open(locked)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new Secrets("ngắn quá", "")).isInstanceOf(IllegalStateException.class);
    }
}
