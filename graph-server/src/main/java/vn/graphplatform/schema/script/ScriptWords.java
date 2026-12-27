package vn.graphplatform.schema.script;

import java.util.Locale;
import java.util.function.Function;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.PropertyKey.AggregateType;
import vn.graphplatform.schema.model.PropertyKey.Cardinality;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/** Mỗi giá trị trong schema ứng với từ nào trong câu lệnh, ví dụ {@code asText} là {@link DataType#TEXT}. */
final class ScriptWords {
    private ScriptWords() {}

    static String of(DataType type) {
        return type == DataType.UUID ? "asUUID" : "as" + camel(type);
    }

    static String of(Cardinality cardinality) {
        return "value" + camel(cardinality);
    }

    static String of(AggregateType type) {
        return "calc" + camel(type);
    }

    static String of(IdStrategy strategy) {
        return "use" + camel(strategy) + "Id";
    }

    static String of(Index.Type type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    /** Chiều ngược lại: tìm giá trị viết đúng như lời gọi này. */
    static <T> T find(T[] values, Function<T, String> word, ScriptCall call) {
        for (T value : values) {
            if (word.apply(value).equals(call.name()) && call.args().isEmpty()) {
                return value;
            }
        }
        throw call.unknown();
    }

    /** {@code CUSTOMIZE_STRING} thành {@code CustomizeString}. */
    private static String camel(Enum<?> value) {
        StringBuilder out = new StringBuilder();
        for (String word : value.name().split("_")) {
            out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }
}
