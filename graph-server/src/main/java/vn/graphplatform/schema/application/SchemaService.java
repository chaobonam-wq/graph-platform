package vn.graphplatform.schema.application;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.api.PermissionService;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.catalog.version.GraphVersion;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.schema.domain.SchemaDraft;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.persistence.SchemaStorage;
import vn.graphplatform.schema.persistence.SchemaStorage.Stored;
import vn.graphplatform.schema.script.SchemaScript;
import vn.graphplatform.schema.script.SchemaScriptWriter;

/**
 * Đọc và đổi schema của một đồ thị. Mỗi việc đổi là một hàm có tên riêng ở đây, và mọi hàm ấy đều đi qua
 * {@link #change}: khóa đồ thị, đọc schema ra bản nháp, sửa bản nháp, lưu phần đã khác, báo cho miền khác. Được đổi gì,
 * không được đổi gì thì xem {@link SchemaDraft}.
 */
@Service
public class SchemaService implements SchemaCatalog {
    private final SchemaReader reader;
    private final SchemaStorage storage;
    private final GraphVersion versions;
    private final PermissionService permissions;
    private final ApplicationEventPublisher events;

    SchemaService(
            SchemaReader reader,
            SchemaStorage storage,
            GraphVersion versions,
            PermissionService permissions,
            ApplicationEventPublisher events) {
        this.reader = reader;
        this.storage = storage;
        this.versions = versions;
        this.permissions = permissions;
        this.events = events;
    }

    // ---- Đọc ----

    @Override
    public Schema seen(Graph graph) {
        return of(graph).only(permissions.on(graph.space(), graph.name()));
    }

    @Override
    public Schema of(Graph graph) {
        return reader.read(graph);
    }

    /** Phần schema người hiện tại được biết, viết thành câu lệnh. */
    public String script(Graph graph) {
        return SchemaScriptWriter.write(seen(graph));
    }

    /** Với mỗi tên, cho biết thuộc tính đó có đang được loại nào dùng không. */
    public Map<String, Boolean> usedPropertyKeys(Graph graph, List<String> names) {
        SchemaDraft draft = new SchemaDraft(graph, of(graph), null);
        Map<String, Boolean> used = new LinkedHashMap<>();
        for (String name : names) {
            used.put(name, draft.isPropertyKeyUsed(name));
        }
        return used;
    }

    /** Với mỗi tên, cho biết loại đỉnh đó có đang được loại cạnh nào nối vào không. */
    public Map<String, Boolean> usedVertexLabels(Graph graph, List<String> names) {
        SchemaDraft draft = new SchemaDraft(graph, of(graph), null);
        Map<String, Boolean> used = new LinkedHashMap<>();
        for (String name : names) {
            used.put(name, draft.isVertexLabelUsed(name));
        }
        return used;
    }

    // ---- Thuộc tính ----

    @Transactional
    public void addPropertyKey(long graphId, PropertyForm form) {
        change(graphId, draft -> draft.addPropertyKey(form));
    }

    @Transactional
    public void changePropertyKey(long graphId, String name, ChangePropertyForm form) {
        change(graphId, draft -> draft.changePropertyKey(name, form));
    }

    /** Bỏ mọi giá trị của một thuộc tính OLAP, để chương trình tính toán ghi lại từ đầu. Khai báo thì vẫn còn. */
    @Transactional
    public void clearPropertyKey(long graphId, String name) {
        change(graphId, draft -> draft.clearPropertyKey(name));
    }

    /** @param skipUsed thuộc tính đang có loại dùng thì bỏ qua thay vì báo lỗi */
    @Transactional
    public void removePropertyKeys(long graphId, List<String> names, boolean skipUsed) {
        change(graphId, draft -> draft.removePropertyKeys(names, skipUsed));
    }

    // ---- Loại đỉnh ----

    @Transactional
    public void addVertexLabel(long graphId, VertexForm form) {
        change(graphId, draft -> draft.addVertexLabel(form));
    }

    @Transactional
    public void changeVertexLabel(long graphId, String name, ChangeForm form) {
        change(graphId, draft -> draft.changeVertexLabel(name, form));
    }

    /** @param skipUsed loại đỉnh đang có loại cạnh nối vào thì bỏ qua thay vì báo lỗi */
    @Transactional
    public void removeVertexLabels(long graphId, List<String> names, boolean skipUsed) {
        change(graphId, draft -> draft.removeVertexLabels(names, skipUsed));
    }

    // ---- Loại cạnh ----

    @Transactional
    public void addEdgeLabel(long graphId, EdgeForm form) {
        change(graphId, draft -> draft.addEdgeLabel(form));
    }

    @Transactional
    public void changeEdgeLabel(long graphId, String name, ChangeForm form) {
        change(graphId, draft -> draft.changeEdgeLabel(name, form));
    }

    @Transactional
    public void removeEdgeLabels(long graphId, List<String> names) {
        change(graphId, draft -> draft.removeEdgeLabels(names));
    }

    /** Đỉnh hoặc cạnh của một loại bị xóa đã được dọn hết, nên bỏ hẳn loại đó. */
    @Transactional
    @Override
    public void labelCleaned(long graphId, Label label) {
        change(graphId, draft -> draft.dropLabel(label));
    }

    // ---- Chỉ mục ----

    @Transactional
    public void rebuildIndex(long graphId, String name) {
        change(graphId, draft -> draft.rebuildIndex(name));
    }

    @Transactional
    @Override
    public void indexBuilt(long graphId, long indexId, boolean success) {
        change(graphId, draft -> draft.finishIndexBuild(indexId, success));
    }

    @Transactional
    @Override
    public void indexCleaned(long graphId, long indexId) {
        change(graphId, draft -> draft.dropIndex(indexId));
    }

    // ---- Câu lệnh schema ----

    @Transactional
    @Override
    public void run(Graph graph, String script) {
        change(graph.id(), draft -> SchemaScript.run(script, draft));
    }

    @Override
    public void check(Graph graph, String script) {
        SchemaDraft draft =
                new SchemaDraft(graph, of(graph), storage.load(graph.id()).counter());
        SchemaScript.run(script, draft);
    }

    /**
     * Một lần đổi schema: được hết hoặc không được gì. Luôn nằm trong giao dịch của hàm gọi nó. Hai người đổi cùng đồ
     * thị thì người sau chờ người trước ở {@code nextVersion}.
     */
    private void change(long graphId, Consumer<SchemaDraft> work) {
        Graph graph = versions.nextVersion(graphId);
        Stored before = storage.load(graphId);
        SchemaDraft draft = new SchemaDraft(graph, before.toSchema(graph.version()), before.counter());

        work.accept(draft);

        storage.save(graphId, before, draft.schema(), draft.counter());
        draft.events().forEach(events::publishEvent);
    }
}
