package vn.graphplatform.schema.script;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.schema.domain.SchemaDraft;
import vn.graphplatform.schema.domain.SchemaForms.ChangeForm;
import vn.graphplatform.schema.domain.SchemaForms.ChangePropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.script.ScriptForms.IndexOnLabel;
import vn.graphplatform.shared.error.DomainException;

/**
 * Đọc và viết câu lệnh schema kiểu HugeGraph, ví dụ
 * {@code graph.schema().propertyKey('tên').asText().ifNotExist().create()}. Chỉ hiểu các lệnh khai báo bên dưới, không
 * chạy mã nào khác.
 *
 * <p>Mỗi lệnh kết thúc bằng một trong bốn cách như HugeGraph: {@code create()} thêm mới, {@code append()} thêm thuộc
 * tính hay thông tin vào thứ đang có, {@code eliminate()} bỏ bớt thông tin tự đặt, {@code remove()} xóa hẳn.
 */
public final class SchemaScript {
    private static final String ENDINGS = "lệnh phải kết thúc bằng create(), append(), eliminate() hoặc remove()";

    private SchemaScript() {}

    /** Áp dụng từng lệnh vào bản nháp. Báo lỗi kèm số dòng. */
    public static void run(String script, SchemaDraft draft) {
        for (List<ScriptCall> calls : SchemaScriptParser.parse(script)) {
            try {
                apply(calls, draft);
            } catch (DomainException e) {
                throw e.at("Dòng " + calls.getFirst().line());
            }
        }
    }

    private static void apply(List<ScriptCall> calls, SchemaDraft draft) {
        ScriptCall head = calls.getFirst();
        String name = head.text();
        check(calls.size() > 1, ENDINGS);
        List<ScriptCall> options = calls.subList(1, calls.size() - 1);
        switch (calls.getLast().name()) {
            case "create" -> create(head, name, options, draft);
            case "append" -> append(head, name, options, draft);
            case "eliminate" -> eliminate(head, name, options, draft);
            case "remove" -> {
                if (!options.isEmpty()) {
                    throw options.getFirst().unknown();
                }
                remove(head, name, draft);
            }
            default -> throw bad(ENDINGS);
        }
    }

    // ---- create() ----

    private static void create(ScriptCall head, String name, List<ScriptCall> calls, SchemaDraft draft) {
        boolean skipExisting = calls.stream().anyMatch(SchemaScript::saysSkipExisting);
        List<ScriptCall> options =
                calls.stream().filter(call -> !isAboutExisting(call)).toList();
        switch (head.name()) {
            case "propertyKey" -> {
                PropertyForm form = ScriptForms.propertyKey(name, options);
                if (!skipExisting || !draft.hasPropertyKey(name)) {
                    draft.addPropertyKey(form);
                }
            }
            case "vertexLabel" -> {
                VertexForm form = ScriptForms.vertexLabel(name, options);
                if (!skipExisting || !draft.hasVertexLabel(name)) {
                    draft.addVertexLabel(form);
                }
            }
            case "edgeLabel" -> {
                EdgeForm form = ScriptForms.edgeLabel(name, options);
                if (!skipExisting || !draft.hasEdgeLabel(name)) {
                    draft.addEdgeLabel(form);
                }
            }
            case "indexLabel" -> {
                IndexOnLabel index = ScriptForms.indexLabel(name, options);
                if (!skipExisting || !draft.hasIndex(name)) {
                    draft.addIndex(index.vertexLabel(), index.edgeLabel(), index.form());
                }
            }
            default -> throw head.unknown();
        }
    }

    /** {@code ifNotExist()} hoặc {@code checkExist(false)}: đã có thứ cùng tên thì bỏ qua thay vì báo lỗi. */
    private static boolean saysSkipExisting(ScriptCall call) {
        return call.name().equals("ifNotExist") || call.name().equals("checkExist") && !call.flag();
    }

    private static boolean isAboutExisting(ScriptCall call) {
        return call.name().equals("ifNotExist") || call.name().equals("checkExist");
    }

    // ---- append() ----

    /** Thêm vào thứ đang có: thuộc tính, thông tin tự đặt, thời hạn, tên hiện trên hình. */
    private static void append(ScriptCall head, String name, List<ScriptCall> options, SchemaDraft draft) {
        switch (head.name()) {
            case "propertyKey" -> draft.changePropertyKey(name, appendToProperty(options));
            case "vertexLabel" -> draft.changeVertexLabel(name, appendToLabel(options));
            case "edgeLabel" -> draft.changeEdgeLabel(name, appendToLabel(options));
            default -> throw head.unknown();
        }
    }

    private static ChangePropertyForm appendToProperty(List<ScriptCall> options) {
        Map<String, Object> userData = new LinkedHashMap<>();
        for (ScriptCall call : options) {
            if (!call.name().equals("userdata")) {
                throw call.unknown();
            }
            call.addTo(userData);
        }
        return new ChangePropertyForm(userData, List.of());
    }

    private static ChangeForm appendToLabel(List<ScriptCall> options) {
        List<String> added = List.of();
        List<String> nullable = List.of();
        List<String> displayFields = List.of();
        Long ttl = null;
        String ttlStartTime = null;
        Map<String, Object> userData = new LinkedHashMap<>();
        for (ScriptCall call : options) {
            switch (call.name()) {
                case "userdata" -> call.addTo(userData);
                case "properties" -> added = call.texts();
                case "nullableKeys" -> nullable = call.texts();
                case "displayFields" -> displayFields = call.texts();
                case "ttl" -> ttl = call.number();
                case "ttlStartTime" -> ttlStartTime = call.text();
                default -> throw call.unknown();
            }
        }
        List<String> addedNullable = new ArrayList<>(nullable);
        addedNullable.retainAll(added);
        // Để trống được một thuộc tính đang bắt buộc thì cũng là thêm vào.
        List<String> loosened = new ArrayList<>(nullable);
        loosened.removeAll(added);
        return new ChangeForm(
                ScriptForms.style(displayFields),
                ScriptForms.uses(added, addedNullable),
                List.of(),
                List.of(),
                loosened,
                ttl,
                ttlStartTime,
                userData,
                List.of());
    }

    // ---- eliminate() và remove() ----

    private static void eliminate(ScriptCall head, String name, List<ScriptCall> options, SchemaDraft draft) {
        List<String> removed = userDataNames(options);
        ChangeForm change = new ChangeForm(null, List.of(), List.of(), List.of(), List.of(), null, null, null, removed);
        switch (head.name()) {
            case "propertyKey" -> draft.changePropertyKey(name, new ChangePropertyForm(Map.of(), removed));
            case "vertexLabel" -> draft.changeVertexLabel(name, change);
            case "edgeLabel" -> draft.changeEdgeLabel(name, change);
            default -> throw head.unknown();
        }
    }

    /** HugeGraph viết {@code userdata('tên', giá trị)} cả khi bỏ, giá trị ở đó không có nghĩa gì. */
    private static List<String> userDataNames(List<ScriptCall> options) {
        List<String> names = new ArrayList<>();
        for (ScriptCall call : options) {
            boolean named = !call.args().isEmpty() && call.args().getFirst() instanceof String;
            if (!call.name().equals("userdata") || !named) {
                throw call.unknown();
            }
            names.add((String) call.args().getFirst());
        }
        return names;
    }

    private static void remove(ScriptCall head, String name, SchemaDraft draft) {
        switch (head.name()) {
            case "propertyKey" -> draft.removePropertyKey(name);
            case "vertexLabel" -> draft.removeVertexLabel(name);
            case "edgeLabel" -> draft.removeEdgeLabel(name);
            case "indexLabel" -> draft.removeIndex(name);
            default -> throw head.unknown();
        }
    }
}
