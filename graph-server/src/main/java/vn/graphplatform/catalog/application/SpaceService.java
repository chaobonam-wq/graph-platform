package vn.graphplatform.catalog.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.api.SpaceRoleService;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.domain.Space;
import vn.graphplatform.catalog.event.SpaceDeleted;
import vn.graphplatform.catalog.persistence.SpaceRepository;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.shared.text.Names;

/** Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong. */
@Service
public class SpaceService {
    static final int MOST_GRAPHS = 1000;

    private final SpaceRepository spaces;
    private final GraphCatalog graphs;
    private final SpaceRoleService roles;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    SpaceService(
            SpaceRepository spaces,
            GraphCatalog graphs,
            SpaceRoleService roles,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.spaces = spaces;
        this.graphs = graphs;
        this.roles = roles;
        this.permissions = permissions;
        this.events = events;
    }

    /** Lần chạy đầu thì tạo sẵn một không gian để dùng được ngay. */
    @EventListener(LeadershipTaken.class)
    @Transactional
    void onLeadershipTaken() {
        if (spaces.findByName(Space.DEFAULT).isEmpty()) {
            spaces.save(new Space(null, Space.DEFAULT, "Mặc định", "", MOST_GRAPHS, LocalDateTime.now()));
            roles.spaceCreated(Space.DEFAULT);
        }
    }

    public List<Space> mine() {
        List<Space> all = spaces.findAllByOrderById();
        if (permissions.superAdmin()) {
            return all;
        }
        Set<String> mine = permissions.spaces();
        return all.stream().filter(space -> mine.contains(space.name())).toList();
    }

    public Space get(String name) {
        return spaces.findByName(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
    }

    @Transactional
    public Space create(String name, String nickname, String description, Integer maxGraphs) {
        Names.code("không gian", name);
        if (spaces.findByName(name).isPresent()) {
            throw conflict("Đã có không gian '%s'", name);
        }
        roles.spaceCreated(name);
        return spaces.save(new Space(
                null,
                name,
                Names.display(nickname, name),
                Names.note(description),
                limit(maxGraphs),
                LocalDateTime.now()));
    }

    @Transactional
    public Space update(String name, String nickname, String description, Integer maxGraphs) {
        Space old = spaces.lock(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
        return spaces.save(new Space(
                old.id(),
                name,
                Names.display(nickname, old.nickname()),
                description == null ? old.description() : Names.note(description),
                maxGraphs == null || !permissions.superAdmin() ? old.maxGraphs() : limit(maxGraphs),
                old.createdAt()));
    }

    @Transactional
    public void delete(String name) {
        check(!Space.DEFAULT.equals(name), "Không xóa được không gian mặc định");
        Space space = spaces.lock(name).orElseThrow(() -> missing("Không có không gian '%s'", name));
        check(graphs.count(name) == 0, "Không gian còn đồ thị, hãy xóa hết đồ thị trước");
        spaces.deleteById(space.id());
        roles.spaceDeleted(name);
        events.publishEvent(new SpaceDeleted(name));
    }

    private static int limit(Integer wanted) {
        if (wanted == null || wanted <= 0) {
            return MOST_GRAPHS;
        }
        return Math.min(wanted, MOST_GRAPHS);
    }
}
