package vn.graphplatform.cluster.single;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.ContextRestartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.graphplatform.cluster.api.Cluster;
import vn.graphplatform.cluster.config.ClusterSettings;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.cluster.model.ClusterMember;

/** Chỉ có một máy chủ: nó luôn là máy chính. */
@Component
@EnableConfigurationProperties(ClusterSettings.class)
@ConditionalOnBooleanProperty(name = "graph.cluster.enabled", havingValue = false, matchIfMissing = true)
class SingleServer implements Cluster {
    private final ApplicationEventPublisher events;

    SingleServer(ClusterSettings settings, ApplicationEventPublisher events) {
        this.events = events;
        // Ghi mà không qua nhật ký chung thì các máy còn lại không biết, và lần sau vào cụm thì dữ liệu mỗi nơi một
        // khác.
        if (used(settings.directory())) {
            throw new IllegalStateException("Dữ liệu ở máy này thuộc một cụm (có nhật ký ở " + settings.directory()
                    + "). Muốn tách nó ra chạy một mình thì xóa thư mục đó trước; muốn chạy trong "
                    + "cụm thì bật graph.cluster.enabled");
        }
    }

    private static boolean used(Path directory) {
        if (!Files.isDirectory(directory)) {
            return false;
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.findAny().isPresent();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Spring cho tạm dừng rồi chạy lại thì cũng nhận vai lại, để những việc đã dừng được chạy tiếp. */
    @EventListener({ApplicationReadyEvent.class, ContextRestartedEvent.class})
    void start() {
        events.publishEvent(new LeadershipTaken(0));
    }

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public boolean leading() {
        return true;
    }

    @Override
    public List<Server> servers() {
        return List.of();
    }

    @Override
    public void handOver(String id) {
        throw alone();
    }

    @Override
    public void add(ClusterMember clusterMember) {
        throw alone();
    }

    @Override
    public void remove(String id) {
        throw alone();
    }

    private static RuntimeException alone() {
        return bad("Máy chủ này đang chạy một mình, không thuộc cụm nào");
    }
}
