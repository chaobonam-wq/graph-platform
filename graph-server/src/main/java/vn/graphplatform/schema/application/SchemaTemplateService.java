package vn.graphplatform.schema.application;

import static vn.graphplatform.shared.error.DomainException.conflict;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.schema.domain.SchemaCounter;
import vn.graphplatform.schema.domain.SchemaDraft;
import vn.graphplatform.schema.domain.SchemaTemplate;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.persistence.SchemaTemplateRepository;
import vn.graphplatform.schema.script.SchemaScript;
import vn.graphplatform.shared.text.Names;

/** Giữ các mẫu cấu trúc. Mẫu nào cũng được chạy thử trước khi lưu. */
@Service
public class SchemaTemplateService {
    private static final Graph EMPTY =
            new Graph(0L, "", "", "", "", 0, false, false, Graph.Changes.OFF, "", LocalDateTime.MIN);

    private final SchemaTemplateRepository templates;
    private final GraphCatalog graphs;

    SchemaTemplateService(SchemaTemplateRepository templates, GraphCatalog graphs) {
        this.templates = templates;
        this.graphs = graphs;
    }

    public List<SchemaTemplate> list(String space) {
        return templates.findBySpaceOrderByName(space);
    }

    public SchemaTemplate get(String space, String name) {
        return templates.findBySpaceAndName(space, name).orElseThrow(() -> missing("Không có mẫu cấu trúc '%s'", name));
    }

    @Transactional
    public SchemaTemplate create(String space, String name, String script) {
        graphs.checkSpace(space);
        Names.code("mẫu cấu trúc", name);
        if (templates.findBySpaceAndName(space, name).isPresent()) {
            throw conflict("Đã có mẫu cấu trúc '%s'", name);
        }
        LocalDateTime now = LocalDateTime.now();
        return templates.save(new SchemaTemplate(null, space, name, checked(script), CurrentUser.name(), now, now));
    }

    @Transactional
    public SchemaTemplate update(String space, String name, String script) {
        SchemaTemplate old = get(space, name);
        return templates.save(new SchemaTemplate(
                old.id(), space, name, checked(script), old.creator(), old.createdAt(), LocalDateTime.now()));
    }

    @Transactional
    public void delete(String space, String name) {
        templates.deleteById(get(space, name).id());
    }

    void deleteBySpace(String space) {
        templates.deleteBySpace(space);
    }

    /** Chạy thử trên một schema trống, để không lưu mẫu sai. */
    private static String checked(String script) {
        Schema empty = new Schema(0, List.of(), List.of(), List.of());
        SchemaScript.run(script, new SchemaDraft(EMPTY, empty, new SchemaCounter(0L, 0, 0, 0, 0)));
        return script;
    }
}
