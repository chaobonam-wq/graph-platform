package vn.graphplatform.schema.script;

import static vn.graphplatform.shared.error.DomainException.check;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.graphplatform.schema.domain.SchemaForms.EdgeForm;
import vn.graphplatform.schema.domain.SchemaForms.IndexForm;
import vn.graphplatform.schema.domain.SchemaForms.PropertyForm;
import vn.graphplatform.schema.domain.SchemaForms.UseForm;
import vn.graphplatform.schema.domain.SchemaForms.VertexForm;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/** Đổi các lời gọi của một lệnh {@code create()} thành mẫu khai báo, giống hệt mẫu mà giao diện gửi lên. */
final class ScriptForms {
    private ScriptForms() {}

    /** Những lựa chọn mà loại đỉnh và loại cạnh đều có. */
    private static final class LabelOptions {
        private List<String> properties = List.of();
        private List<String> nullable = List.of();
        private boolean labelIndex = true;
        private long ttl;
        private String ttlStartTime;
        private final Map<String, Object> userData = new LinkedHashMap<>();

        /** @return false nếu lời gọi này không phải lựa chọn chung, nơi gọi phải tự xử lý */
        private boolean accepts(ScriptCall call) {
            switch (call.name()) {
                case "properties" -> properties = call.texts();
                case "nullableKeys" -> nullable = call.texts();
                case "enableLabelIndex" -> labelIndex = call.flag();
                case "ttl" -> ttl = call.number();
                case "ttlStartTime" -> ttlStartTime = call.text();
                case "userdata" -> call.addTo(userData);
                default -> {
                    return false;
                }
            }
            return true;
        }
    }

    static PropertyForm propertyKey(String name, List<ScriptCall> options) {
        DataType type = DataType.TEXT;
        Cardinality cardinality = Cardinality.SINGLE;
        AggregateType aggregate = AggregateType.NONE;
        WriteType writeType = WriteType.OLTP;
        Map<String, Object> userData = new LinkedHashMap<>();
        for (ScriptCall call : options) {
            switch (call.name()) {
                case "writeType" -> writeType = writeType(call);
                case "calcMax", "calcMin", "calcSum", "calcOld", "calcSet", "calcList" ->
                    aggregate = ScriptWords.find(AggregateType.values(), ScriptWords::of, call);
                case "valueSingle", "valueList", "valueSet" ->
                    cardinality = ScriptWords.find(Cardinality.values(), ScriptWords::of, call);
                case "userdata" -> call.addTo(userData);
                default -> type = ScriptWords.find(DataType.values(), ScriptWords::of, call);
            }
        }
        return new PropertyForm(name, type, cardinality, aggregate, writeType, userData);
    }

    private static WriteType writeType(ScriptCall call) {
        for (WriteType type : WriteType.values()) {
            if (call.args().equals(List.of(type.name()))) {
                return type;
            }
        }
        throw call.unknown();
    }

    static VertexForm vertexLabel(String name, List<ScriptCall> options) {
        LabelOptions common = new LabelOptions();
        IdStrategy strategy = null;
        List<String> primaryKeys = List.of();
        List<String> displayFields = List.of();
        for (ScriptCall call : options) {
            if (common.accepts(call)) {
                continue;
            }
            switch (call.name()) {
                case "primaryKeys" -> primaryKeys = call.texts();
                case "displayFields" -> displayFields = call.texts();
                default -> strategy = ScriptWords.find(IdStrategy.values(), ScriptWords::of, call);
            }
        }
        if (strategy == null) {
            strategy = primaryKeys.isEmpty() ? IdStrategy.AUTOMATIC : IdStrategy.PRIMARY_KEY;
        }
        return new VertexForm(
                name,
                strategy,
                uses(common.properties, common.nullable),
                primaryKeys,
                List.of(),
                common.labelIndex,
                common.ttl,
                common.ttlStartTime,
                style(displayFields),
                common.userData);
    }

    static EdgeForm edgeLabel(String name, List<ScriptCall> options) {
        LabelOptions common = new LabelOptions();
        EdgeLabel.Type type = EdgeLabel.Type.NORMAL;
        String parent = null;
        String source = null;
        String target = null;
        boolean multiTimes = false;
        List<String> sortKeys = List.of();
        for (ScriptCall call : options) {
            if (common.accepts(call)) {
                continue;
            }
            switch (call.name()) {
                case "asBase" -> type = EdgeLabel.Type.PARENT;
                case "withBase" -> {
                    type = EdgeLabel.Type.SUB;
                    parent = call.text();
                }
                case "sourceLabel" -> source = call.text();
                case "targetLabel" -> target = call.text();
                case "link" -> {
                    check(call.args().size() == 2, "link() cần hai chuỗi: loại đỉnh nguồn và loại đỉnh đích");
                    source = call.texts().getFirst();
                    target = call.texts().getLast();
                }
                case "singleTime" -> multiTimes = false;
                case "multiTimes" -> multiTimes = true;
                case "sortKeys" -> sortKeys = call.texts();
                default -> throw call.unknown();
            }
        }
        List<UseForm> properties = uses(common.properties, common.nullable);
        return new EdgeForm(
                name,
                type,
                parent,
                source,
                target,
                multiTimes,
                properties,
                sortKeys,
                List.of(),
                common.labelIndex,
                common.ttl,
                common.ttlStartTime,
                null,
                common.userData);
    }

    /**
     * Khai báo một chỉ mục và loại chứa nó.
     *
     * @param vertexLabel null nếu là chỉ mục của loại cạnh
     * @param edgeLabel null nếu là chỉ mục của loại đỉnh
     */
    record IndexOnLabel(String vertexLabel, String edgeLabel, IndexForm form) {}

    static IndexOnLabel indexLabel(String name, List<ScriptCall> options) {
        String vertexLabel = null;
        String edgeLabel = null;
        List<String> fields = List.of();
        Index.Type type = Index.Type.SECONDARY;
        boolean rebuild = true;
        Map<String, Object> userData = new LinkedHashMap<>();
        for (ScriptCall call : options) {
            switch (call.name()) {
                case "onV" -> vertexLabel = call.text();
                case "onE" -> edgeLabel = call.text();
                case "by" -> fields = call.texts();
                case "rebuild" -> rebuild = call.flag();
                case "userdata" -> call.addTo(userData);
                default -> type = ScriptWords.find(Index.Type.values(), ScriptWords::of, call);
            }
        }
        check(vertexLabel == null ^ edgeLabel == null, "chỉ mục cần onV() hoặc onE()");
        return new IndexOnLabel(vertexLabel, edgeLabel, new IndexForm(name, type, fields, userData, rebuild));
    }

    static List<UseForm> uses(List<String> properties, List<String> nullable) {
        for (String name : nullable) {
            check(properties.contains(name), "nullableKeys(): '%s' không nằm trong properties()", name);
        }
        return properties.stream()
                .map(name -> new UseForm(name, nullable.contains(name)))
                .toList();
    }

    /** @return null nếu không chọn gì, tức là để nguyên hình thức đang có */
    static Map<String, Object> style(List<String> displayFields) {
        return displayFields.isEmpty() ? null : Map.of("display_fields", displayFields);
    }
}
