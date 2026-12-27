package vn.graphplatform.shared.security;

import static vn.graphplatform.shared.error.DomainException.conflict;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.encrypt.AesGcmBytesEncryptor;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.stereotype.Component;

/**
 * Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI. Chìa để giải
 * mã nằm ngoài cơ sở dữ liệu, nên ai chỉ lấy được bản sao của cơ sở dữ liệu thì không đọc được.
 */
@Component
public class Secrets {
    private static final int KEY_BYTES = 32;

    private final BytesEncryptor cipher;

    /** @param key 32 byte viết dạng base64; để trống thì tự sinh một lần rồi cất vào {@code file} */
    Secrets(@Value("${graph.secret-key:}") String key, @Value("${graph.secret-key-file:./data/secret.key}") String file)
            throws IOException {
        byte[] bytes = decode(key.isBlank() ? load(Path.of(file)) : key);
        cipher = AesGcmBytesEncryptor.withSecretKey(new SecretKeySpec(bytes, "AES"))
                .build();
    }

    public String lock(String secret) {
        return Base64.getEncoder().encodeToString(cipher.encrypt(secret.getBytes(StandardCharsets.UTF_8)));
    }

    /** Báo lỗi nếu nội dung bị sửa, hoặc đã mã hóa bằng khóa khác. */
    public String open(String locked) {
        try {
            return new String(cipher.decrypt(Base64.getDecoder().decode(locked)), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw conflict("Khóa mã hóa của máy chủ đã đổi nên không đọc được mật khẩu và khóa đã lưu, hãy nhập lại");
        }
    }

    private static byte[] decode(String key) {
        try {
            byte[] bytes = Base64.getDecoder().decode(key.strip());
            if (bytes.length == KEY_BYTES) {
                return bytes;
            }
        } catch (IllegalArgumentException e) {
            // Báo lỗi chung ở dưới.
        }
        throw new IllegalStateException("graph.secret-key phải là 32 byte viết dạng base64");
    }

    private static String load(Path file) throws IOException {
        if (Files.exists(file)) {
            return Files.readString(file);
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        String key = Base64.getEncoder()
                .encodeToString(KeyGenerators.secureRandom(KEY_BYTES).generateKey());
        Files.writeString(file, key, StandardOpenOption.CREATE_NEW);
        // Chỉ người chạy máy chủ đọc được. Windows không có kiểu quyền này, ở đó theo quyền của thư mục.
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        }
        return key;
    }
}
