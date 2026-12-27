package vn.graphplatform.ingest.relational.domain;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import vn.graphplatform.ingest.connector.DatabaseTable;
import vn.graphplatform.ingest.connector.DatabaseTable.ForeignKey;
import vn.graphplatform.ingest.connector.DatabaseTable.Name;
import vn.graphplatform.ingest.load.Mapping;
import vn.graphplatform.ingest.load.Mapping.EdgeRule;
import vn.graphplatform.ingest.relational.domain.DatabasePlan.Use;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;

/**
 * Những gì người dùng đã quyết định ở lần nhập trước: bảng nào thành gì, cột nào nối đi đâu, gọi là gì, theo chiều nào.
 *
 * <p>Lần sau đề xuất lại y như vậy. Nhờ thế người dùng chỉ phải chọn một lần, còn máy không cần đoán ý họ bằng luật
 * viết sẵn.
 */
final class PastImports {
    private final Map<Name, DatabaseTable> tables;
    private final Map<Name, Mapping> mappings;
    private final Schema schema;
    /** Tên loại đỉnh → bảng sinh ra loại đỉnh ấy. */
    private final Map<String, Name> owners = new HashMap<>();

    /** @param mappings bảng → ánh xạ của lần nhập gần nhất. Bảng chưa nhập bao giờ thì không có ở đây */
    PastImports(Map<Name, DatabaseTable> tables, Map<Name, Mapping> mappings, Schema schema) {
        this.tables = tables;
        this.mappings = mappings;
        this.schema = schema;
        for (DatabaseTable table : tables.values()) {
            if (mainLabel(table).isPresent() && !isExtension(table)) {
                owners.putIfAbsent(mainLabel(table).get(), table.name());
            }
        }
    }

    /** Lần trước mỗi dòng của bảng này thành gì. */
    Optional<Use> use(DatabaseTable table) {
        Mapping past = mappings.get(table.name());
        if (past == null || past.vertices().isEmpty()) {
            return Optional.empty();
        }
        if (pairRule(table).isPresent()) {
            return Optional.of(Use.EDGE);
        }
        return Optional.of(isExtension(table) ? Use.EXTEND : Use.VERTEX);
    }

    /** Tên loại đỉnh mà lần trước người dùng đặt cho bảng này. */
    Optional<String> vertexLabel(DatabaseTable table) {
        return mainLabel(table).filter(label -> table.name().equals(owners.get(label)));
    }

    /** Quy tắc của bảng mà mỗi dòng là một cạnh: không đầu nào là khóa của chính bảng ấy. */
    Optional<EdgeRule> pairRule(DatabaseTable table) {
        List<EdgeRule> rules = rules(table);
        boolean pair = rules.size() == 1
                && !isKey(table, rules.getFirst().source())
                && !isKey(table, rules.getFirst().target());
        return pair ? Optional.of(rules.getFirst()) : Optional.empty();
    }

    /** Quy tắc mà lần trước mối nối này đã sinh ra. */
    Optional<EdgeRule> rule(DatabaseTable table, ForeignKey link) {
        return rules(table).stream()
                .filter(rule ->
                        rule.source().equals(link.columns()) || rule.target().equals(link.columns()))
                .findFirst();
    }

    /**
     * Lần trước người dùng có dùng mối nối này không.
     *
     * @return rỗng nếu lần trước chưa có cột này, nên chưa ai quyết định
     */
    Optional<Boolean> used(DatabaseTable table, ForeignKey link) {
        Mapping past = mappings.get(table.name());
        if (past == null) {
            return Optional.empty();
        }
        if (isKey(table, link.columns())) {
            return Optional.of(isExtension(table) && mainLabel(table).equals(mainLabel(tables.get(link.target()))));
        }
        if (rule(table, link).isPresent()) {
            return Optional.of(true);
        }
        boolean keptAsProperty =
                past.vertices().stream().anyMatch(rule -> rule.fields().values().containsAll(link.columns()));
        return keptAsProperty ? Optional.of(false) : Optional.empty();
    }

    /** Những mối nối lần trước người dùng tự thêm, mà nguồn không khai báo và máy cũng không thấy. */
    List<ForeignKey> addedByUser(DatabaseTable table, List<ForeignKey> known) {
        Predicate<List<String>> isNew = columns -> !isKey(table, columns)
                && known.stream().noneMatch(link -> link.columns().equals(columns));
        return rules(table).stream()
                .flatMap(rule -> {
                    Optional<EdgeLabel> label = edgeLabel(rule.label());
                    if (label.isEmpty()) {
                        return Stream.empty();
                    }
                    return Stream.of(
                                    isNew.test(rule.source())
                                            ? link(
                                                    table,
                                                    rule.source(),
                                                    label.get().sourceLabel())
                                            : Optional.<ForeignKey>empty(),
                                    isNew.test(rule.target())
                                            ? link(
                                                    table,
                                                    rule.target(),
                                                    label.get().targetLabel())
                                            : Optional.<ForeignKey>empty())
                            .flatMap(Optional::stream);
                })
                .toList();
    }

    private Optional<ForeignKey> link(DatabaseTable table, List<String> columns, String targetLabel) {
        Name owner = owners.get(targetLabel);
        if (owner == null) {
            return Optional.empty();
        }
        List<String> key = tables.get(owner).primaryKey();
        boolean stillThere = table.columns().stream()
                .map(DatabaseTable.Column::name)
                .toList()
                .containsAll(columns);
        return stillThere && key.size() == columns.size()
                ? Optional.of(new ForeignKey(columns, owner, key))
                : Optional.empty();
    }

    Optional<EdgeLabel> edgeLabel(String name) {
        return schema.edgeLabels().stream()
                .filter(label -> label.name().equals(name))
                .findFirst();
    }

    /** Khóa của bảng này cũng là khóa của bảng khác, và lần trước cả hai cùng ghi vào một loại đỉnh. */
    private boolean isExtension(DatabaseTable table) {
        return table.foreignKeys().stream()
                .filter(link -> !link.target().equals(table.name())
                        && isKey(table, link.columns())
                        && tables.containsKey(link.target()))
                .anyMatch(link ->
                        mainLabel(table).isPresent() && mainLabel(table).equals(mainLabel(tables.get(link.target()))));
    }

    /**
     * Loại đỉnh mà mỗi dòng của bảng này được ghi vào, nếu loại ấy còn trong đồ thị và vẫn phân biệt các đỉnh bằng khóa
     * của bảng.
     */
    private Optional<String> mainLabel(DatabaseTable table) {
        Mapping past = mappings.get(table.name());
        if (past == null || past.vertices().isEmpty() || pairRule(table).isPresent()) {
            return Optional.empty();
        }
        String label = past.vertices().getFirst().label();
        return schema.vertexLabels().stream()
                .filter(known -> known.name().equals(label)
                        && known.primaryKeys().size() == table.primaryKey().size())
                .map(VertexLabel::name)
                .findFirst();
    }

    private List<EdgeRule> rules(DatabaseTable table) {
        Mapping past = mappings.get(table.name());
        return past == null ? List.of() : past.edges();
    }

    private static boolean isKey(DatabaseTable table, List<String> columns) {
        return !columns.isEmpty()
                && columns.size() == table.primaryKey().size()
                && new HashSet<>(columns).equals(new HashSet<>(table.primaryKey()));
    }
}
