package vn.graphplatform.shared.runtime;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.scheduling.support.CronExpression;

/** Lịch chạy định kỳ, viết theo kiểu cron của Spring: giây phút giờ ngày tháng thứ. */
public final class Cron {
    private static final Duration SHORTEST = Duration.ofMinutes(5);

    private Cron() {}

    /** Lần chạy kế tiếp sau một thời điểm. Báo lỗi nếu viết sai, không bao giờ chạy, hoặc chạy quá dày. */
    public static LocalDateTime next(String expression, LocalDateTime after) {
        CronExpression cron;
        try {
            cron = CronExpression.parse(expression == null ? "" : expression.strip());
        } catch (IllegalArgumentException e) {
            throw bad(
                    "Lịch '%s' viết sai, cần sáu phần: giây phút giờ ngày tháng thứ, "
                            + "ví dụ '0 0 2 * * *' là 2 giờ sáng mỗi ngày",
                    expression);
        }
        LocalDateTime next = cron.next(after);
        check(next != null, "Lịch '%s' không bao giờ chạy", expression);
        LocalDateTime second = cron.next(next);
        check(
                second == null
                        || !Duration.between(next, second).minus(SHORTEST).isNegative(),
                "Lịch '%s' chạy quá dày, hai lần phải cách nhau ít nhất %d phút",
                expression,
                SHORTEST.toMinutes());
        return next;
    }
}
