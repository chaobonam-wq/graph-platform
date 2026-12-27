package vn.graphplatform.operations.audit.application;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import vn.graphplatform.auth.event.ExternalSignIn;
import vn.graphplatform.operations.application.DisplayNames;
import vn.graphplatform.operations.audit.domain.AuditEntry;
import vn.graphplatform.operations.audit.domain.AuditFilter;
import vn.graphplatform.operations.audit.persistence.AuditCriteria;
import vn.graphplatform.operations.audit.persistence.AuditRepository;
import vn.graphplatform.shared.paging.Page;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.shared.runtime.WriteBehind;

/** Nhật ký: ai đã làm gì, lúc nào, có được không. */
@Service
public class AuditLog {
    private static final Logger LOG = LoggerFactory.getLogger(AuditLog.class);
    private static final int LARGEST_PAGE = 100;

    private final AuditRepository entries;
    private final DisplayNames displayNames;
    private final Duration keep;
    private final WriteBehind<AuditEntry> frequent;

    AuditLog(AuditRepository entries, DisplayNames displayNames, @Value("${graph.audit.keep:90d}") Duration keep) {
        this.entries = entries;
        this.displayNames = displayNames;
        this.keep = keep;
        this.frequent = new WriteBehind<>("nhật ký", entries::saveAll);
    }

    @PreDestroy
    void stop() {
        frequent.close();
    }

    /** Cho những việc xảy ra liên tục, xem {@link vn.graphplatform.web.api.Audit#often()}. */
    public void addSoon(AuditEntry entry) {
        frequent.add(entry);
    }

    /** Việc đã làm xong rồi, nên không ghi được nhật ký thì cũng không báo hỏng cho người dùng. */
    public void add(AuditEntry entry) {
        try {
            entries.save(entry);
        } catch (RuntimeException e) {
            LOG.error("Không ghi được nhật ký cho '{}'", entry.action(), e);
        }
    }

    /** @param place nơi việc đó xảy ra, viết bằng tên hiển thị */
    record Row(
            long id,
            LocalDateTime createdAt,
            String username,
            String address,
            String action,
            String space,
            String graph,
            String place,
            String target,
            int status,
            long duration) {}

    /** Mới nhất đứng trước. */
    public Page<Row> page(AuditFilter filter, Paging paging) {
        frequent.flush();
        AuditCriteria wanted =
                AuditCriteria.of(filter, displayNames.spaces(filter.space()), displayNames.graphs(filter.graph()));
        long size = paging.all() ? LARGEST_PAGE : Math.min(paging.size(), LARGEST_PAGE);
        DisplayNames.Known known = displayNames.known();
        return Page.of(entries.page(wanted, size, paging.offset()), entries.count(wanted), paging)
                .map(entry -> row(entry, known));
    }

    private static Row row(AuditEntry entry, DisplayNames.Known known) {
        return new Row(
                entry.id(),
                entry.createdAt(),
                entry.username(),
                entry.address(),
                entry.action(),
                entry.space(),
                entry.graph(),
                known.of(entry.space(), entry.graph()),
                entry.target(),
                entry.status(),
                entry.duration());
    }

    @EventListener
    void onExternalSignIn(ExternalSignIn event) {
        add(new AuditEntry(
                null,
                LocalDateTime.now(),
                cut(event.username(), 64),
                event.address(),
                event.what(),
                null,
                null,
                null,
                event.status(),
                0));
    }

    @Scheduled(fixedDelayString = "1h")
    public void deleteOld() {
        entries.deleteBefore(LocalDateTime.now().minus(keep));
    }

    public static String cut(String text, int length) {
        return text == null || text.length() <= length ? text : text.substring(0, length);
    }
}
