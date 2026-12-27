package vn.graphplatform.query.cypher.plan;

import java.util.Locale;
import java.util.Optional;
import vn.graphplatform.query.cypher.plan.MatchPlan.Hint;
import vn.graphplatform.query.cypher.syntax.Expr;
import vn.graphplatform.query.cypher.syntax.ExprText;
import vn.graphplatform.query.model.QueryPlan.Advice;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Index;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;

/** Câu phải đọc hết một loại vì thiếu chỉ mục thì nên thêm chỉ mục nào. */
final class IndexAdvisor {
    private IndexAdvisor() {}

    /** Rỗng nếu điều kiện này không nói về {@code variable}, hoặc có thêm chỉ mục cũng không nhanh hơn. */
    static Optional<Advice> advise(Schema schema, Label label, Expr condition, String variable) {
        if (condition instanceof Expr.BinaryOf(Expr.Binary operator, Expr left, Expr _)
                && (operator == Expr.Binary.CONTAINS
                        || operator == Expr.Binary.STARTS_WITH
                        || operator == Expr.Binary.ENDS_WITH)) {
            String key = IndexHints.key(schema, left, variable);
            return usable(label, key)
                    .filter(property -> property.dataType() == DataType.TEXT)
                    .map(property -> advice(
                            label,
                            key,
                            Index.Type.SEARCH,
                            ". Sau đó viết search(" + ExprText.name(variable) + "." + key + ", '…') thay cho "
                                    + operator.name().replace('_', ' ')));
        }
        Hint hint = IndexHints.of(schema, condition, variable);
        if (hint == null) {
            return Optional.empty();
        }
        return usable(label, hint.key())
                .flatMap(property -> type(hint, property))
                .map(type -> advice(label, hint.key(), type, ""));
    }

    private static Optional<Property> usable(Label label, String key) {
        return key == null ? Optional.empty() : label.property(key);
    }

    private static Optional<Index.Type> type(Hint hint, Property property) {
        boolean ordered = property.dataType().ordered() && property.single();
        return switch (hint.operator()) {
            case EQ, IN, CONTAINS -> Optional.of(ordered ? Index.Type.RANGE : Index.Type.SECONDARY);
            case LT, LTE, GT, GTE -> ordered ? Optional.of(Index.Type.RANGE) : Optional.empty();
            case SEARCH -> Optional.of(Index.Type.SEARCH);
            default -> Optional.empty();
        };
    }

    private static Advice advice(Label label, String key, Index.Type type, String more) {
        String kind = switch (type) {
            case RANGE -> "RANGE";
            case SEARCH -> "SEARCH";
            default -> "SECONDARY";
        };
        String script = "schema.indexLabel('%s_theo_%s').%s('%s').by('%s').%s().create();"
                .formatted(
                        label.name(),
                        key,
                        label instanceof EdgeLabel ? "onE" : "onV",
                        label.name(),
                        key,
                        kind.toLowerCase(Locale.ROOT));
        return new Advice(
                "Phải đọc hết loại '" + label.name() + "' vì thuộc tính '" + key + "' chưa có chỉ mục. Thêm chỉ mục "
                        + kind + " cho nó thì nhanh hơn" + more,
                script);
    }
}
