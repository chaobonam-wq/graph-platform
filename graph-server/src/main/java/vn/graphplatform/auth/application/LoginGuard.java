package vn.graphplatform.auth.application;

import static vn.graphplatform.shared.error.DomainException.busy;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Tạm khóa một tên khi đăng nhập sai nhiều lần liền, để không dò được mật khẩu. Tên không có thật cũng bị khóa y như
 * vậy.
 */
@Component
class LoginGuard {
    private static final int TRIES = 5;
    private static final long LOCKED = Duration.ofMinutes(1).toNanos();
    private static final int MOST_NAMES = 10_000;

    private record Attempts(int count, long last) {}

    private final Map<String, Attempts> attempts = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > MOST_NAMES;
        }
    };

    /**
     * Gọi trước khi kiểm tra mật khẩu. Lần thử nào cũng tính là sai cho tới khi biết là đúng, nên thử nhiều lần cùng
     * lúc cũng không lách được.
     */
    synchronized void enter(String name) {
        Attempts before = attempts.get(name);
        long now = System.nanoTime();
        boolean fresh = before == null || now - before.last > LOCKED;
        if (!fresh && before.count >= TRIES) {
            throw busy("Đăng nhập sai nhiều lần liền nên tên này tạm khóa, hãy thử lại sau 1 phút");
        }
        attempts.put(name, new Attempts(fresh ? 1 : before.count + 1, now));
    }

    synchronized void succeeded(String name) {
        attempts.remove(name);
    }
}
