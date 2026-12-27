package vn.graphplatform.ingest.load;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import vn.graphplatform.graphdata.model.Merge;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/**
 * Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào.
 *
 * @param nullValues những chữ được coi là không có giá trị, ngoài ô trống
 * @param dateFormat ngày giờ viết theo kiểu nào, ví dụ {@code dd/MM/yyyy}; để trống là {@code 2026-01-31 08:00:00}
 * @param decimalComma số viết kiểu 1.234,5
 * @param listSeparator dấu ngăn các phần tử trong một ô có nhiều giá trị
 * @param values tên cột → chữ trong nguồn → chữ thay vào
 * @param maxErrors quá số dòng hỏng này thì dừng
 */
public record Mapping(
        List<VertexRule> vertices,
        List<EdgeRule> edges,
        List<String> nullValues,
        String dateFormat,
        boolean decimalComma,
        String listSeparator,
        Map<String, Map<String, String>> values,
        Integer maxErrors) {
    static final String EPOCH_SECONDS = "epoch_s";
    static final String EPOCH_MILLIS = "epoch_ms";
    private static final int MOST_RULES = 50;
    private static final int MOST_ERRORS = 100_000;

    /** Cùng ánh xạ, nhưng số và ngày trong nguồn viết theo kiểu này. */
    public Mapping reading(String dateFormat, boolean decimalComma) {
        return new Mapping(vertices, edges, nullValues, dateFormat, decimalComma, listSeparator, values, maxErrors);
    }

    /** Gặp đỉnh hoặc cạnh đã có thì làm gì. */
    public enum Existing {
        /** Chỉ sửa những thuộc tính có trong ánh xạ và có giá trị. */
        MERGE,
        /** Thay toàn bộ thuộc tính. */
        REPLACE,
        /** Giữ nguyên. */
        KEEP
    }

    /** Phần chung của hai loại quy tắc. */
    public sealed interface Rule {
        String label();

        /** Tên thuộc tính → tên cột. */
        Map<String, String> fields();

        Existing exists();

        /** Tên thuộc tính → cách gộp với giá trị đang có. Không nói thì là ghi đè. */
        Map<String, Merge> merges();
    }

    /** @param id cột chứa ID, chỉ cần với loại đỉnh do người dùng đặt ID */
    public record VertexRule(
            String label, String id, Map<String, String> fields, Existing exists, Map<String, Merge> merges)
            implements Rule {
        public VertexRule {
            id = id == null || id.isBlank() ? null : id;
            fields = fields == null ? Map.of() : fields;
            exists = exists == null ? Existing.MERGE : exists;
            merges = merges == null ? Map.of() : merges;
        }
    }

    /** @param source các cột cho biết đỉnh nguồn: đủ các khóa chính theo thứ tự, hoặc cột chứa ID */
    public record EdgeRule(
            String label,
            List<String> source,
            List<String> target,
            Map<String, String> fields,
            Existing exists,
            Map<String, Merge> merges)
            implements Rule {
        public EdgeRule {
            source = source == null ? List.of() : source;
            target = target == null ? List.of() : target;
            fields = fields == null ? Map.of() : fields;
            exists = exists == null ? Existing.MERGE : exists;
            merges = merges == null ? Map.of() : merges;
        }
    }

    public Mapping {
        vertices = vertices == null ? List.of() : vertices;
        edges = edges == null ? List.of() : edges;
        nullValues = nullValues == null
                ? List.of()
                : nullValues.stream().map(String::strip).toList();
        dateFormat = dateFormat == null || dateFormat.isBlank() ? null : dateFormat.strip();
        listSeparator = listSeparator == null || listSeparator.isEmpty() ? "," : listSeparator;
        values = values == null ? Map.of() : values;
        maxErrors = maxErrors == null ? 500 : maxErrors;
    }

    private Stream<Rule> rules() {
        return Stream.concat(vertices.stream(), edges.stream());
    }

    /** Báo lỗi nếu ánh xạ không khớp với schema. */
    public void validate(Schema schema) {
        check(!vertices.isEmpty() || !edges.isEmpty(), "Chưa khai báo loại đỉnh hay loại cạnh nào");
        check(vertices.size() + edges.size() <= MOST_RULES, "Mỗi việc nhập khai báo tối đa %d loại", MOST_RULES);
        check(maxErrors >= 0 && maxErrors <= MOST_ERRORS, "Số dòng hỏng cho phép phải từ 0 đến %,d", MOST_ERRORS);
        formatter(dateFormat);
        for (VertexRule rule : vertices) {
            VertexLabel label = schema.vertexLabel(rule.label());
            boolean custom = label.idStrategy() != IdStrategy.PRIMARY_KEY && label.idStrategy() != IdStrategy.AUTOMATIC;
            check(
                    custom == (rule.id() != null),
                    custom ? "Loại đỉnh '%s' cần một cột làm ID" : "Loại đỉnh '%s' tự đặt ID, không chọn cột làm ID",
                    label.name());
            validate(rule, label, label.primaryKeys());
        }
        for (EdgeRule rule : edges) {
            EdgeLabel label = schema.edgeLabel(rule.label());
            check(
                    label.edgelabelType() != EdgeLabel.Type.PARENT,
                    "'%s' là loại cha, hãy chọn một loại con",
                    label.name());
            validateEnd("nguồn", rule.source(), schema.vertexLabel(label.sourceLabel()), label);
            validateEnd("đích", rule.target(), schema.vertexLabel(label.targetLabel()), label);
            validate(rule, label, label.sortKeys());
        }
    }

    private static void validate(Rule rule, Label label, List<String> keys) {
        rule.fields().forEach((name, column) -> {
            check(label.property(name).isPresent(), "Loại '%s' không có thuộc tính '%s'", label.name(), name);
            check(
                    column != null && !column.isBlank(),
                    "Thuộc tính '%s' của loại '%s' chưa chọn cột",
                    name,
                    label.name());
        });
        for (Property property : label.properties()) {
            check(
                    property.nullable() || rule.fields().containsKey(property.name()),
                    "Loại '%s' bắt buộc có thuộc tính '%s', hãy chọn cột cho nó",
                    label.name(),
                    property.name());
        }
        rule.merges().forEach((name, merge) -> {
            check(
                    rule.fields().containsKey(name),
                    "Thuộc tính '%s' của loại '%s' có cách gộp mà chưa chọn cột",
                    name,
                    label.name());
            check(
                    !keys.contains(name) || merge == Merge.OVERRIDE,
                    "Thuộc tính '%s' của loại '%s' là khóa nên không gộp được",
                    name,
                    label.name());
            check(
                    merge.fits(label.property(name).orElseThrow()),
                    "Kiểu của thuộc tính '%s' (loại '%s') không gộp theo cách này được",
                    name,
                    label.name());
        });
    }

    private static void validateEnd(String end, List<String> columns, VertexLabel vertex, EdgeLabel label) {
        int needed = Math.max(1, vertex.primaryKeys().size());
        check(
                columns.size() == needed && columns.stream().noneMatch(column -> column == null || column.isBlank()),
                "Loại cạnh '%s' cần %d cột để tìm đỉnh %s: %s",
                label.name(),
                needed,
                end,
                vertex.primaryKeys().isEmpty() ? "ID" : String.join(", ", vertex.primaryKeys()));
    }

    /** Nội dung của một ô sau khi bỏ khoảng trắng và thay chữ, null nếu ô đó không có giá trị. */
    Object value(String column, SourceRow sourceRow) {
        Object value = sourceRow.values().get(column);
        if (value instanceof String text) {
            String clean = text.strip();
            if (clean.isEmpty() || nullValues.contains(clean)) {
                return null;
            }
            value = clean;
        }
        Map<String, String> replaced = values.get(column);
        return replaced == null || value == null
                ? value
                : replaced.getOrDefault(SourceRow.text(value), SourceRow.text(value));
    }

    /** Báo lỗi nếu nguồn thiếu cột mà ánh xạ cần. */
    void validateColumns(List<String> columns) {
        Stream.concat(
                        rules().flatMap(rule -> rule.fields().values().stream()),
                        Stream.concat(
                                vertices.stream().map(VertexRule::id).filter(Objects::nonNull),
                                edges.stream()
                                        .flatMap(
                                                rule -> Stream.concat(rule.source().stream(), rule.target().stream()))))
                .forEach(column -> check(
                        columns.contains(column),
                        "Nguồn không có cột '%s'. Các cột đang có: %s",
                        column,
                        String.join(", ", columns)));
    }

    /**
     * Quy tắc này chỉ cần đỉnh có mặt để nối tới, không ghi thêm gì vào đỉnh đã có. Đó là đỉnh ở đầu kia của một quan
     * hệ. Loại có thời hạn sống thì không tính, vì ghi lại là gia hạn.
     */
    static boolean refers(VertexRule rule, VertexLabel label) {
        if (rule.exists() == Existing.REPLACE || label.idStrategy() == IdStrategy.AUTOMATIC || label.ttl() > 0) {
            return false;
        }
        return label.idStrategy() == IdStrategy.PRIMARY_KEY
                ? rule.fields().keySet().equals(Set.copyOf(label.primaryKeys()))
                : rule.fields().isEmpty();
    }

    /** Nhập cùng một dòng hai lần thì ra kết quả khác với nhập một lần. */
    boolean adds(Schema schema) {
        return rules().anyMatch(rule -> rule.exists() == Existing.MERGE
                        && rule.merges().values().stream().anyMatch(Merge::adds))
                || vertices.stream()
                        .anyMatch(rule -> schema.vertexLabel(rule.label()).idStrategy() == IdStrategy.AUTOMATIC);
    }

    /** Null nếu không cần: ngày giờ viết theo kiểu mặc định, hoặc là một con số. */
    static DateTimeFormatter formatter(String format) {
        if (format == null || format.equals(EPOCH_SECONDS) || format.equals(EPOCH_MILLIS)) {
            return null;
        }
        try {
            // Trong Java, 'y' cần thêm chữ chỉ trước hay sau công nguyên thì mới kiểm tra chặt được, còn 'u' thì không.
            return DateTimeFormatter.ofPattern(format.replace('y', 'u')).withResolverStyle(ResolverStyle.STRICT);
        } catch (IllegalArgumentException e) {
            throw bad("Kiểu ngày giờ '%s' không hợp lệ, ví dụ đúng: dd/MM/yyyy HH:mm", format);
        }
    }
}
