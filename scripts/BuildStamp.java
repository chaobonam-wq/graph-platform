import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

import static java.nio.file.StandardCopyOption.*;

// Chạy từ graph-server bằng JDK. Giờ sửa của JAR có thể cố định để build lặp lại được.
class BuildStamp {
    static final Path HERE = Path.of(".");
    static final Path TARGET = Path.of("target");
    static final Path JAR = TARGET.resolve("graph-server-0.1.0-SNAPSHOT.jar");
    static final Path STAMP = TARGET.resolve("chay.sha256");

    static String hash(Path path) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(path)) {
            var buffer = new byte[65536];
            for (int n; (n = input.read(buffer)) != -1;) sha.update(buffer, 0, n);
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    // Đưa tên và nội dung vào cùng dấu vân tay để phát hiện cả đổi tên và xóa file.
    static String inputs(Path root, Path copy) throws Exception {
        var files = new java.util.ArrayList<>(List.of(
                Path.of("pom.xml"), Path.of("checkstyle.xml"), Path.of("spotbugs-exclude.xml")));
        try (var tree = Files.walk(root.resolve("src/main"))) {
            files.addAll(tree.filter(Files::isRegularFile).map(root::relativize).sorted().toList());
        }
        var sha = MessageDigest.getInstance("SHA-256");
        for (Path file : files) {
            Path path = root.resolve(file);
            if (copy != null) {
                var dest = copy.resolve(file);
                Files.createDirectories(dest.getParent());
                path = Files.copy(path, dest);
            }
            sha.update((file.toString().replace('\\', '/') + "\0" + hash(path))
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    static boolean current() throws Exception {
        return Files.isRegularFile(JAR) && Files.isRegularFile(STAMP)
                && Files.readString(STAMP).equals(inputs(HERE, null) + "\n" + hash(JAR));
    }

    static void install(Path build, String expected) throws Exception {
        Path artifact = build.resolve(JAR);
        String digest = hash(artifact);
        if (!expected.equals(inputs(HERE, null))) throw new IOException("Mã nguồn đã thay đổi khi đóng gói. Chạy lại.");
        Files.move(artifact, JAR, ATOMIC_MOVE, REPLACE_EXISTING);
        Files.writeString(STAMP, expected + "\n" + digest);
    }

    public static void main(String[] args) throws Exception {
        if (current()) return;
        System.out.println("Cần đóng gói lại máy chủ bằng Maven. Vui lòng đợi...");
        // Thư mục mới không lẫn lớp đã bị xóa. Không dọn target của người dùng.
        Files.createDirectories(TARGET);
        Path stage = Files.createTempDirectory(TARGET, "chay-");
        try {
            String expected = inputs(HERE, stage);
            int result = new ProcessBuilder("cmd.exe", "/d", "/c", "mvn.cmd", "-q",
                    "-Dmaven.test.skip=true", "package")
                    .directory(stage.toFile()).inheritIO().start().waitFor();
            if (result != 0) throw new IOException("Maven không đóng gói được. Kiểm tra Maven 3.9+ và JDK 25.");
            install(stage, expected);
        } finally {
            try (var tree = Files.walk(stage)) {
                for (Path item : tree.sorted(Comparator.reverseOrder()).toList()) Files.delete(item);
            }
        }
    }
}
