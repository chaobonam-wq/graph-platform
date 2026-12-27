package vn.graphplatform.catalog.application;

import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.api.SpaceRoleService;
import vn.graphplatform.auth.model.SpaceAccess;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.api.GraphLifecycle;
import vn.graphplatform.catalog.api.GraphSettings;
import vn.graphplatform.catalog.domain.Space;
import vn.graphplatform.catalog.domain.UnusedStore;
import vn.graphplatform.catalog.event.GraphCleared;
import vn.graphplatform.catalog.event.GraphCloned;
import vn.graphplatform.catalog.event.GraphCreated;
import vn.graphplatform.catalog.event.GraphDeleted;
import vn.graphplatform.catalog.event.GraphReplaced;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.model.Graph.Changes;
import vn.graphplatform.catalog.persistence.GraphRepository;
import vn.graphplatform.catalog.persistence.SpaceRepository;
import vn.graphplatform.catalog.persistence.UnusedStoreRepository;
import vn.graphplatform.catalog.storage.GraphStoreAccess;
import vn.graphplatform.catalog.version.GraphVersion;
import vn.graphplatform.cluster.event.LeadershipTaken;
import vn.graphplatform.shared.text.Names;
import vn.graphplatform.store.engine.GraphStore;
import vn.graphplatform.store.engine.GraphStores;

/**
 * Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung {@link KnownGraphs}. Miền khác chỉ thấy hợp
 * đồng mình cần, nên sau này tách lớp này ra thì không ai phải sửa theo.
 */
@Service
public class GraphService implements GraphCatalog, GraphLifecycle, GraphSettings, GraphStoreAccess, GraphVersion {
    private final GraphRepository graphs;
    private final SpaceRepository spaces;
    private final UnusedStoreRepository unused;
    private final GraphStores stores;
    private final SpaceRoleService roles;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;
    private final KnownGraphs known = new KnownGraphs();

    GraphService(
            GraphRepository graphs,
            SpaceRepository spaces,
            UnusedStoreRepository unused,
            GraphStores stores,
            SpaceRoleService roles,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.graphs = graphs;
        this.spaces = spaces;
        this.unused = unused;
        this.stores = stores;
        this.roles = roles;
        this.permissions = permissions;
        this.events = events;
    }

    /**
     * Trong lúc máy này chỉ đứng chờ thì máy chính đã đổi các đồ thị mà không báo cho nó. Phải quên trước khi có ai hỏi
     * tới.
     */
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @EventListener(LeadershipTaken.class)
    void onLeadershipTaken() {
        known.forget();
    }

    @Override
    public Graph get(String space, String name) {
        return graphs.findBySpaceAndName(space, name).orElseThrow(() -> missing("Không có đồ thị '%s'", name));
    }

    @Override
    public Optional<Graph> find(long id) {
        return known.find(id, () -> graphs.findById(id));
    }

    @Override
    public List<Graph> list(String space) {
        SpaceAccess access = permissions.in(space);
        return graphs.findBySpaceOrderByName(space).stream()
                .filter(graph -> access.on(graph.name()).any())
                .toList();
    }

    @Override
    public List<Graph> all() {
        return graphs.findAll();
    }

    @Override
    public int count(String space) {
        return graphs.countBySpace(space);
    }

    @Override
    public Map<String, String> spaceNames() {
        return spaces.findAll().stream().collect(Collectors.toMap(Space::name, Space::nickname));
    }

    @Override
    public void checkSpace(String space) {
        if (spaces.findByName(space).isEmpty()) {
            throw missing("Không có không gian '%s'", space);
        }
    }

    @Override
    public GraphStore store(Graph graph) {
        return stores.open(graph.store());
    }

    @Transactional
    @Override
    public Graph create(String space, String name, String nickname, String template) {
        Graph graph = add(space, name, nickname, stores::create);
        events.publishEvent(new GraphCreated(graph, template == null || template.isBlank() ? null : template));
        return graph;
    }

    @Transactional
    @Override
    public Graph copy(Graph source, String space, String name, String nickname, boolean data) {
        // Giữ bản gốc để schema của nó không đổi trong lúc chép.
        Graph current = nextVersion(source.id());
        Graph copy = add(space, name, nickname, data ? store -> stores.copy(current.store(), store) : stores::create);
        events.publishEvent(new GraphCloned(current, copy));
        return copy;
    }

    @Transactional
    @Override
    public Graph rename(Graph graph, String nickname) {
        return graphs.save(nextVersion(graph.id()).withNickname(Names.display(nickname, graph.name())));
    }

    @Transactional
    @Override
    public Graph showResults(Graph graph, boolean show) {
        return graphs.save(nextVersion(graph.id()).withReadOlap(show));
    }

    @Transactional
    @Override
    public Graph sendChanges(Graph graph, Changes changes) {
        return graphs.save(nextVersion(graph.id()).withChanges(changes));
    }

    @Override
    public List<Graph> sending() {
        return graphs.findByChangesNot(Changes.OFF);
    }

    @Transactional
    @Override
    public void clear(Graph graph) {
        Graph current = nextVersion(graph.id());
        unused.save(new UnusedStore(null, current.store()));
        events.publishEvent(new GraphCleared(graphs.save(current.withStore(newStore(stores::create)))));
    }

    @Transactional
    @Override
    public Graph replace(Graph graph, Path prepared) {
        Graph current = nextVersion(graph.id());
        unused.save(new UnusedStore(null, current.store()));
        Graph replaced = graphs.save(current.withStore(newStore(store -> stores.adopt(prepared, store))));
        events.publishEvent(new GraphReplaced(replaced));
        return replaced;
    }

    @Transactional
    @Override
    public void delete(Graph graph) {
        Graph current = nextVersion(graph.id());
        graphs.deleteById(current.id());
        unused.save(new UnusedStore(null, current.store()));
        roles.graphDeleted(current.space(), current.name());
        events.publishEvent(new GraphDeleted(current));
    }

    @Transactional
    @Override
    public void makeDefault(Graph graph) {
        spaces.lock(graph.space());
        for (Graph other : graphs.findBySpaceOrderByName(graph.space())) {
            boolean wanted = other.id().equals(graph.id());
            if (other.isDefault() != wanted) {
                graphs.save(nextVersion(other.id()).withDefault(wanted));
            }
        }
    }

    @Transactional
    @Override
    public Graph nextVersion(long id) {
        known.changing(id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                known.changed(id);
            }
        });
        if (graphs.nextVersion(id) == 0) {
            throw missing("Đồ thị vừa bị xóa");
        }
        return graphs.findById(id).orElseThrow();
    }

    private Graph add(String spaceName, String name, String nickname, Consumer<String> fill) {
        Space space = spaces.lock(spaceName).orElseThrow(() -> missing("Không có không gian '%s'", spaceName));
        Names.code("đồ thị", name);
        graphs.findBySpaceAndName(spaceName, name).ifPresent(old -> {
            throw conflict("Đã có đồ thị '%s' mang tên kỹ thuật '%s'. Hãy đặt tên khác", old.nickname(), name);
        });
        int count = graphs.countBySpace(spaceName);
        check(count < space.maxGraphs(), "Không gian '%s' đã đủ %d đồ thị", space.nickname(), space.maxGraphs());
        return graphs.save(new Graph(
                null,
                spaceName,
                name,
                Names.display(nickname, name),
                newStore(fill),
                1,
                count == 0,
                false,
                Changes.OFF,
                CurrentUser.name(),
                LocalDateTime.now()));
    }

    /** Tạo kho mới. Giao dịch SQL không thành thì kho này bị bỏ đi. */
    private String newStore(Consumer<String> fill) {
        String store = GraphStores.newName();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    stores.delete(store);
                }
            }
        });
        fill.accept(store);
        return store;
    }
}
