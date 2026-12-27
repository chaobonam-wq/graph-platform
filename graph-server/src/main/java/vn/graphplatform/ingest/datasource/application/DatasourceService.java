package vn.graphplatform.ingest.datasource.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.forbidden;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.auth.event.AccountDeleted;
import vn.graphplatform.catalog.event.SpaceDeleted;
import vn.graphplatform.ingest.connector.DatabaseSource;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.FileSource;
import vn.graphplatform.ingest.connector.Source;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.connector.Source.Type;
import vn.graphplatform.ingest.connector.UploadStorage;
import vn.graphplatform.ingest.datasource.domain.Datasource;
import vn.graphplatform.ingest.datasource.persistence.DatasourceRepository;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.shared.security.Secrets;
import vn.graphplatform.shared.text.Names;

/** Khai báo, xem thử và mở nguồn dữ liệu. */
@Service
public class DatasourceService {
    private static final Logger LOG = LoggerFactory.getLogger(DatasourceService.class);
    /** Xem thử thì đọc ngần này dòng để biết có những cột nào, nhưng chỉ đưa ra vài dòng đầu. */
    private static final int LOOKED_AT = 100;

    private static final int SHOWN = 20;
    private static final int MOST_SHOWN = 500;

    /** @param password null là giữ mật khẩu đang lưu, chữ trống là bỏ mật khẩu */
    public record Form(String name, Type type, JsonNode config, String password) {
        private Form named(String name) {
            return new Form(name, type, config, password);
        }
    }

    /** Tên các cột và vài dòng đầu của nguồn, để người dùng xem thử. */
    public record Preview(List<String> columns, List<SourceRow> rows) {}

    /** File này không còn nguồn nào dùng. */
    record FileUnused(String file) {}

    private final DatasourceRepository datasources;
    private final PermissionService permissions;
    private final Secrets secrets;
    private final UploadStorage uploadStorage;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;
    private final Map<Type, Source<?>> sources = new EnumMap<>(Type.class);

    DatasourceService(
            DatasourceRepository datasources,
            PermissionService permissions,
            Secrets secrets,
            UploadStorage uploadStorage,
            JsonMapper json,
            ApplicationEventPublisher events,
            List<Source<?>> sources) {
        this.datasources = datasources;
        this.permissions = permissions;
        this.secrets = secrets;
        this.uploadStorage = uploadStorage;
        this.json = json;
        this.events = events;
        sources.forEach(source -> this.sources.put(source.type(), source));
    }

    public List<Datasource> list(String space) {
        return datasources.findBySpaceOrderByIdDesc(space);
    }

    public Datasource get(String space, long id) {
        return datasources
                .findById(id)
                .filter(source -> source.space().equals(space))
                .orElseThrow(() -> missing("Không có nguồn dữ liệu %d", id));
    }

    public long uses(Datasource source) {
        return datasources.countJobs(source.id());
    }

    /** Số việc nhập dùng mỗi nguồn. Nguồn chưa ai dùng thì không có trong kết quả. */
    public Map<Long, Long> uses(String space) {
        return datasources.usedIn(space).stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    /** Nối ra máy chủ khác thì phải là quản trị không gian; file và đồ thị thì người khai báo tự lo được. */
    public boolean mayEdit(Datasource source) {
        return permissions.admin(source.space())
                || !connects(source.type()) && source.creator().equals(CurrentUser.name());
    }

    private static boolean connects(Type type) {
        return type != Type.FILE && type != Type.GRAPH;
    }

    @Transactional
    public Datasource create(String space, Form form) {
        LocalDateTime now = LocalDateTime.now();
        return datasources.save(prepare(
                new Datasource(null, space, form.name(), form.type(), null, null, CurrentUser.name(), now, now), form));
    }

    @Transactional
    public Datasource update(String space, long id, Form form) {
        Datasource old = hold(space, id);
        check(old.type() == form.type(), "Không đổi được loại của nguồn, hãy tạo nguồn khác");
        Datasource changed = datasources.save(prepare(old, form));
        if (!Objects.equals(file(old), file(changed))) {
            events.publishEvent(new FileUnused(file(old)));
        }
        return changed;
    }

    /**
     * Lưu nguồn cho một việc nhập do hệ thống lập. Không bao giờ ghi đè nguồn mà việc khác đang dùng: đồ thị khác trong
     * cùng không gian có thể đã có nguồn trùng tên. Khi ấy nguồn mới mang tên khác, thêm số ở cuối.
     *
     * @param current nguồn mà việc ấy đang dùng, null nếu việc chưa có
     */
    @Transactional
    public Datasource saveForJob(String space, Long current, Form form) {
        Map<Long, Long> uses = uses(space);
        List<Datasource> all = list(space);
        Optional<Datasource> own = all.stream()
                .filter(source -> source.id().equals(current) && uses.get(current) == 1 && replaceable(source, form))
                .findFirst();
        if (own.isPresent()) {
            return update(space, current, form.named(own.get().name()));
        }

        Map<String, Datasource> byName = all.stream().collect(Collectors.toMap(Datasource::name, Function.identity()));
        for (int turn = 1; ; turn++) {
            Form named = turn == 1 ? form : form.named(Names.numbered(form.name(), turn));
            Datasource same = byName.get(named.name());
            if (same == null) {
                return create(space, named);
            }
            if (!uses.containsKey(same.id()) && replaceable(same, form)) {
                return update(space, same.id(), named);
            }
        }
    }

    private boolean replaceable(Datasource source, Form form) {
        return source.type() == form.type() && mayEdit(source);
    }

    @Transactional
    public void delete(String space, long id) {
        Datasource source = hold(space, id);
        long uses = uses(source);
        if (uses > 0) {
            throw conflict("Nguồn '%s' đang được %d việc nhập dùng nên chưa xóa được", source.name(), uses);
        }
        datasources.delete(source);
        if (source.type() == Type.FILE) {
            events.publishEvent(new FileUnused(file(source)));
        }
    }

    /** Giữ nguồn này để sửa hoặc xóa, và đọc lại bản mới nhất. */
    private Datasource hold(String space, long id) {
        Datasource source = datasources
                .hold(id)
                .filter(now -> now.space().equals(space))
                .orElseThrow(() -> missing("Không có nguồn dữ liệu %d", id));
        checkOwner(source);
        return source;
    }

    private void checkOwner(Datasource source) {
        if (!mayEdit(source)) {
            throw forbidden("Nguồn '%s' chỉ người tạo hoặc quản trị không gian sửa được", source.name());
        }
    }

    /** Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu. */
    private Datasource prepare(Datasource old, Form form) {
        String name = Names.display(form.name(), "");
        check(!name.isEmpty(), "Chưa đặt tên cho nguồn");
        Datasource changed = configure(old, form);
        datasources
                .findBySpaceAndName(old.space(), name)
                .filter(other -> !other.id().equals(old.id()))
                .ifPresent(other -> {
                    throw conflict("Đã có nguồn tên '%s'", name);
                });
        if (changed.type() == Type.FILE) {
            boolean taken = datasources.findByType(Type.FILE).stream()
                    .anyMatch(
                            other -> !other.id().equals(old.id()) && file(other).equals(file(changed)));
            check(!taken, "File này đã thuộc về một nguồn khác, hãy tải lên lần nữa");
        }
        return new Datasource(
                old.id(),
                old.space(),
                name,
                changed.type(),
                changed.config(),
                changed.secret(),
                old.creator(),
                old.createdAt(),
                LocalDateTime.now());
    }

    private Datasource configure(Datasource old, Form form) {
        check(form.type() != null && form.config() != null, "Chưa chọn loại nguồn");
        if (connects(form.type()) && !permissions.admin(old.space())) {
            throw forbidden("Chỉ quản trị không gian khai báo được nguồn nối ra máy chủ khác");
        }
        String[] targets = new String[2];
        String config = configure(sources.get(form.type()), old, form.config(), targets);
        String secret = old.secret();
        // Đổi địa chỉ mà vẫn dùng mật khẩu đang lưu thì ai sửa được nguồn cũng lấy được mật khẩu, bằng cách trỏ sang
        // máy của họ.
        if (secret != null && form.password() == null) {
            check(targets[0].equals(targets[1]), "Đã đổi địa chỉ hoặc tên đăng nhập, hãy nhập lại mật khẩu");
        }
        if (form.password() != null) {
            secret = form.password().isEmpty() || targets[1] == null ? null : secrets.lock(form.password());
        }
        return new Datasource(
                old.id(),
                old.space(),
                old.name(),
                form.type(),
                config,
                secret,
                old.creator(),
                old.createdAt(),
                old.updatedAt());
    }

    private <C> String configure(Source<C> source, Datasource old, JsonNode raw, String[] targets) {
        C config;
        try {
            config = json.treeToValue(raw, source.config());
        } catch (JacksonException e) {
            throw bad("Cấu hình của nguồn không đúng dạng: %s", e.getOriginalMessage());
        }
        source.validate(old.space(), config);
        if (old.config() != null) {
            targets[0] = source.target(read(old.config(), source.config()));
        }
        targets[1] = source.target(config);
        return json.writeValueAsString(config);
    }

    /** Thử cấu hình chưa lưu. {@code old} là nguồn đang sửa, để dùng lại mật khẩu; null là nguồn mới. */
    public Preview preview(String space, Datasource old, Form form, int shown) {
        check(shown > 0 && shown <= MOST_SHOWN, "Chỉ xem thử được từ 1 tới %d dòng", MOST_SHOWN);
        return preview(draft(space, old, form), shown);
    }

    public Preview preview(Datasource source) {
        return preview(source, SHOWN);
    }

    private Preview preview(Datasource source, int shown) {
        List<SourceRow> rows = new ArrayList<>();
        Set<String> columns = new LinkedHashSet<>();
        try (RowReader reader = open(source, Part.all("preview"))) {
            while (rows.size() < Math.max(shown, LOOKED_AT)) {
                SourceRow sourceRow = reader.next();
                if (sourceRow == null) {
                    break;
                }
                rows.add(sourceRow);
                if (sourceRow.problem() == null) {
                    columns.addAll(sourceRow.values().keySet());
                }
            }
            return new Preview(
                    reader.columns() != null ? reader.columns() : List.copyOf(columns),
                    rows.stream().limit(shown).toList());
        }
    }

    public List<Map<String, String>> tables(String space, Datasource old, Form form) {
        return onDatabase(space, old, form, DatabaseSource::tables);
    }

    /** Cấu trúc của những bảng này. {@code form} chưa cần chọn bảng nào. */
    public List<DatabaseTable> describe(String space, Form form, List<DatabaseTable.Name> names) {
        return onDatabase(space, null, form, (source, config, password) -> source.describe(config, password, names));
    }

    /** Cùng nơi nối tới, nhưng đọc cả bảng này. */
    public Form of(Form form, String name, DatabaseTable.Name table) {
        return new Form(
                name,
                form.type(),
                json.valueToTree(json.treeToValue(form.config(), DatabaseSource.Config.class)
                        .of(table)),
                form.password());
    }

    @FunctionalInterface
    private interface DatabaseWork<T> {
        T run(DatabaseSource source, DatabaseSource.Config config, String password);
    }

    private <T> T onDatabase(String space, Datasource old, Form form, DatabaseWork<T> work) {
        check(form.type() == Type.DATABASE && form.config() != null, "Chỉ cơ sở dữ liệu mới có bảng");
        // Lúc này người dùng chưa chọn bảng, nên đưa tạm một tên để phần còn lại vẫn được kiểm tra như thường.
        Form whole = of(form, form.name(), new DatabaseTable.Name(null, "x"));
        Datasource draft = draft(space, old, whole);
        return work.run(
                (DatabaseSource) sources.get(Type.DATABASE),
                read(draft.config(), DatabaseSource.Config.class),
                password(draft));
    }

    private Datasource draft(String space, Datasource old, Form form) {
        if (old != null) {
            checkOwner(old);
        }
        return configure(
                old != null
                        ? old
                        : new Datasource(null, space, "", form.type(), null, null, CurrentUser.name(), null, null),
                form);
    }

    /** Mở nguồn để đọc, với quyền của người hiện tại. */
    public RowReader open(Datasource source, Part part) {
        return open(sources.get(source.type()), source, part);
    }

    private <C> RowReader open(Source<C> type, Datasource source, Part part) {
        C config = read(source.config(), type.config());
        // Kiểm lại lúc mở, vì danh sách máy chủ được phép có thể đã đổi từ lúc lưu.
        type.validate(source.space(), config);
        return type.open(source.space(), config, password(source), part);
    }

    private String password(Datasource source) {
        return source.secret() == null ? null : secrets.open(source.secret());
    }

    /** Đọc lại JSON do chính miền này đã lưu. */
    public <T> T read(String text, Class<T> type) {
        return json.readValue(text, type);
    }

    private String file(Datasource source) {
        return source.type() == Type.FILE
                ? read(source.config(), FileSource.Config.class).file()
                : null;
    }

    @TransactionalEventListener
    void afterFileUnused(FileUnused event) {
        uploadStorage.delete(event.file());
    }

    @EventListener
    void onSpaceDeleted(SpaceDeleted event) {
        for (Datasource source : list(event.space())) {
            datasources.delete(source);
            if (source.type() == Type.FILE) {
                events.publishEvent(new FileUnused(file(source)));
            }
        }
    }

    @EventListener
    void onAccountDeleted(AccountDeleted event) {
        datasources.forget(event.username());
    }

    /** Có người tải file lên rồi bỏ ngang, không tạo nguồn. */
    @Scheduled(fixedDelayString = "PT1H")
    void deleteUnusedFiles() {
        try {
            uploadStorage.deleteUnused(
                    datasources.findByType(Type.FILE).stream().map(this::file).collect(Collectors.toSet()));
        } catch (IOException e) {
            LOG.warn("Không dọn được file tải lên, sẽ thử lại sau", e);
        }
    }
}
