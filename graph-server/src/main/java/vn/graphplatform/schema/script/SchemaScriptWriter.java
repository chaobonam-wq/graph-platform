package vn.graphplatform.schema.script;

import java.util.List;
import java.util.Map;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.WriteType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.Status;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Viết cả schema thành câu lệnh. Chạy lại trên đồ thị trống thì được đúng các khai báo này, trừ màu sắc, cỡ chữ và
 * những thông tin tự đặt không phải là chữ, số nguyên hay đúng sai.
 */
public final class SchemaScriptWriter {
    private final StringBuilder out = new StringBuilder();

    private SchemaScriptWriter() {}

    public static String write(Schema schema) {
        SchemaScriptWriter writer = new SchemaScriptWriter();
        schema.properties().forEach(writer::propertyKey);
        schema.vertexLabels().forEach(writer::vertexLabel);
        // Loại cha phải có trước loại con.
        for (EdgeLabel label : schema.edgeLabels()) {
            if (label.edgelabelType() == EdgeLabel.Type.PARENT) {
                writer.parentEdgeLabel(label);
            }
        }
        for (EdgeLabel label : schema.edgeLabels()) {
            if (label.edgelabelType() != EdgeLabel.Type.PARENT) {
                writer.edgeLabel(label);
            }
        }
        schema.vertexLabels().forEach(label -> writer.indexes("onV", label));
        schema.edgeLabels().forEach(label -> writer.indexes("onE", label));
        return writer.out.toString();
    }

    private void propertyKey(PropertyKey key) {
        begin("propertyKey", key.name());
        call(ScriptWords.of(key.dataType()));
        if (key.cardinality() != Cardinality.SINGLE) {
            call(ScriptWords.of(key.cardinality()));
        }
        if (key.aggregateType() != AggregateType.NONE) {
            call(ScriptWords.of(key.aggregateType()));
        }
        if (key.writeType() != WriteType.OLTP) {
            call("writeType", key.writeType().name());
        }
        userData(key.userData());
        end();
    }

    private void vertexLabel(VertexLabel label) {
        begin("vertexLabel", label.name());
        call(ScriptWords.of(label.idStrategy()));
        commonOptions(label, label.openLabelIndex());
        callIfAny("primaryKeys", label.primaryKeys());
        callIfAny("displayFields", label.displayFields());
        end();
    }

    private void parentEdgeLabel(EdgeLabel label) {
        begin("edgeLabel", label.name());
        call("asBase");
        userData(label.userData());
        end();
    }

    private void edgeLabel(EdgeLabel label) {
        begin("edgeLabel", label.name());
        if (label.parentLabel() != null) {
            call("withBase", label.parentLabel());
        }
        call("link", label.sourceLabel(), label.targetLabel());
        if (label.linkMultiTimes()) {
            call("multiTimes");
        }
        commonOptions(label, label.openLabelIndex());
        callIfAny("sortKeys", label.sortKeys());
        end();
    }

    private void commonOptions(Label label, boolean labelIndex) {
        callIfAny("properties", label.properties().stream().map(Property::name).toList());
        callIfAny(
                "nullableKeys",
                label.properties().stream()
                        .filter(Property::nullable)
                        .map(Property::name)
                        .toList());
        if (!labelIndex) {
            out.append(".enableLabelIndex(false)");
        }
        if (label.ttl() > 0) {
            out.append(".ttl(").append(label.ttl()).append("L)");
        }
        if (label.ttlStartTime() != null) {
            call("ttlStartTime", label.ttlStartTime());
        }
        userData(label.userData());
    }

    private void indexes(String on, Label label) {
        for (Index index : label.propertyIndexes()) {
            if (index.status() == Status.DELETING) {
                continue;
            }
            begin("indexLabel", index.name());
            call(on, label.name());
            callIfAny("by", index.fields());
            call(ScriptWords.of(index.type()));
            userData(index.userData());
            end();
        }
    }

    private void userData(Map<String, Object> userData) {
        userData.forEach((name, value) -> {
            if (value instanceof String text) {
                call("userdata", name, text);
            } else if (value instanceof Integer || value instanceof Long || value instanceof Boolean) {
                out.append(".userdata(")
                        .append(quote(name))
                        .append(", ")
                        .append(value)
                        .append(')');
            }
        });
    }

    // ---- Viết từng lời gọi ----

    private void begin(String what, String name) {
        out.append("graph.schema()");
        call(what, name);
    }

    private void end() {
        out.append(".ifNotExist().create();\n");
    }

    private void callIfAny(String name, List<String> args) {
        if (!args.isEmpty()) {
            call(name, args.toArray(String[]::new));
        }
    }

    private void call(String name, String... args) {
        out.append('.').append(name).append('(');
        for (int i = 0; i < args.length; i++) {
            out.append(i == 0 ? "" : ", ").append(quote(args[i]));
        }
        out.append(')');
    }

    private static String quote(String text) {
        String escaped = text.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
        return "'" + escaped + "'";
    }
}
