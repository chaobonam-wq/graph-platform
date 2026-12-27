package vn.graphplatform.ai.gateway.application;

import static vn.graphplatform.shared.error.DomainException.check;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.ai.gateway.domain.AiOption;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.persistence.AiOptionRepository;
import vn.graphplatform.auth.api.CurrentUser;

/** Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không. */
@Service
public class AiOptions {
    private static final int LONGEST = 20_000;
    private static final String MCP = "mcp";

    private final AiOptionRepository options;

    AiOptions(AiOptionRepository options) {
        this.options = options;
    }

    /** Lời dặn đang dùng. */
    public String prompt(Prompt prompt) {
        return customized(prompt).orElseGet(() -> text(name(prompt)));
    }

    /** Lời dặn quản trị viên đã sửa, hoặc rỗng nếu đang dùng bản có sẵn. */
    public Optional<String> customized(Prompt prompt) {
        return options.findByName(name(prompt)).map(AiOption::content);
    }

    /** @param content chữ trống là quay về bản có sẵn */
    @Transactional
    public void customize(Prompt prompt, String content) {
        String text = content == null ? "" : content.strip();
        check(text.length() <= LONGEST, "Lời dặn dài tối đa %d ký tự", LONGEST);
        set(name(prompt), text.isEmpty() || text.equals(text(name(prompt))) ? null : text);
    }

    /** Trợ lý AI bên ngoài có được dùng máy chủ này không. Mặc định là không. */
    public boolean mcp() {
        return options.findByName(MCP).isPresent();
    }

    @Transactional
    public void mcp(boolean open) {
        set(MCP, open ? "open" : null);
    }

    private void set(String name, String content) {
        Optional<AiOption> old = options.findByName(name);
        if (content == null) {
            old.ifPresent(options::delete);
        } else {
            options.save(new AiOption(
                    old.map(AiOption::id).orElse(null), name, content, CurrentUser.name(), LocalDateTime.now()));
        }
    }

    private static String name(Prompt prompt) {
        return prompt.name().toLowerCase(Locale.ROOT);
    }

    /** Một đoạn chữ viết sẵn cho mô hình, nằm trong thư mục {@code ai} của chương trình. */
    public static String text(String name) {
        try (InputStream in = AiOptions.class.getResourceAsStream("/ai/" + name + ".txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
