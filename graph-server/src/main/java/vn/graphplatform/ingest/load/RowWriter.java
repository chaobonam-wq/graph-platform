package vn.graphplatform.ingest.load;

import static vn.graphplatform.shared.error.DomainException.bad;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import vn.graphplatform.graphdata.api.GraphWriteSession;
import vn.graphplatform.graphdata.model.IfExists;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.ingest.load.Mapping.EdgeRule;
import vn.graphplatform.ingest.load.Mapping.Existing;
import vn.graphplatform.ingest.load.Mapping.Rule;
import vn.graphplatform.ingest.load.Mapping.VertexRule;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.model.VertexLabel.IdStrategy;

/** Biến từng dòng của nguồn thành đỉnh và cạnh, theo ánh xạ và theo schema ở thời điểm ghi. */
final class RowWriter {
    /** Giờ có kèm múi giờ, kiểu JSON hay dùng: 2026-01-31T08:00:00Z. */
    private static final Pattern WITH_ZONE = Pattern.compile("[^T]*+T.*(Z|[+-]\\d\\d:\\d\\d)");

    private final Mapping mapping;
    private final GraphWriteSession editor;
    private final Schema schema;
    private final DateTimeFormatter dates;

    RowWriter(Mapping mapping, GraphWriteSession editor) {
        this.mapping = mapping;
        this.editor = editor;
        this.schema = editor.schema();
        this.dates = Mapping.formatter(mapping.dateFormat());
    }

    /** Ghi các đỉnh của dòng này, trả về số đỉnh. Dòng để trống khóa của loại nào thì không có đỉnh loại đó. */
    int vertices(SourceRow sourceRow) {
        int count = 0;
        for (VertexRule rule : mapping.vertices()) {
            VertexLabel label = schema.vertexLabel(rule.label());
            Map<String, Object> values = fields(rule, label, sourceRow);
            Object id = rule.id() == null ? null : mapping.value(rule.id(), sourceRow);
            boolean blank = switch (label.idStrategy()) {
                case PRIMARY_KEY -> label.primaryKeys().stream().anyMatch(key -> values.get(key) == null);
                case AUTOMATIC -> values.isEmpty();
                case CUSTOMIZE_STRING, CUSTOMIZE_NUMBER, CUSTOMIZE_UUID -> id == null;
            };
            if (blank) {
                continue;
            }
            count++;
            if (Mapping.refers(rule, label)
                    && editor.vertex(editor.vertexId(
                                    label.name(),
                                    id != null
                                            ? List.of(id)
                                            : label.primaryKeys().stream()
                                                    .map(values::get)
                                                    .toList()))
                            != null) {
                continue;
            }
            if (rule.exists() == Existing.MERGE) {
                editor.mergeVertex(rule.label(), id, values, rule.merges());
            } else {
                editor.addVertex(rule.label(), id, values, ifExists(rule));
            }
        }
        return count;
    }

    /** Ghi các cạnh của dòng này, trả về số cạnh. Dòng để trống một đầu thì không có cạnh. */
    int edges(SourceRow sourceRow) {
        int count = 0;
        for (EdgeRule rule : mapping.edges()) {
            EdgeLabel label = schema.edgeLabel(rule.label());
            List<Object> sources = ends(rule.source(), schema.vertexLabel(label.sourceLabel()), sourceRow);
            List<Object> targets = ends(rule.target(), schema.vertexLabel(label.targetLabel()), sourceRow);
            if (sources.isEmpty() || targets.isEmpty()) {
                continue;
            }
            Map<String, Object> values = fields(rule, label, sourceRow);
            for (Object source : sources) {
                for (Object target : targets) {
                    if (rule.exists() == Existing.MERGE) {
                        editor.mergeEdge(rule.label(), source, target, values, rule.merges());
                    } else {
                        editor.addEdge(rule.label(), source, target, values, ifExists(rule));
                    }
                    count++;
                }
            }
        }
        return count;
    }

    private static IfExists ifExists(Rule rule) {
        return rule.exists() == Existing.KEEP ? IfExists.KEEP : IfExists.REPLACE;
    }

    /** ID các đỉnh ở một đầu cạnh. Nguồn JSON có thể để cả danh sách trong một cột, khi đó mỗi phần tử là một cạnh. */
    private List<Object> ends(List<String> columns, VertexLabel label, SourceRow sourceRow) {
        if (columns.size() == 1 && mapping.value(columns.getFirst(), sourceRow) instanceof List<?> many) {
            return many.stream()
                    .filter(Objects::nonNull)
                    .map(one -> end(label, List.of(one)))
                    .toList();
        }
        List<Object> keys = columns.stream()
                .map(column -> mapping.value(column, sourceRow))
                .filter(Objects::nonNull)
                .toList();
        return keys.size() < columns.size() ? List.of() : List.of(end(label, keys));
    }

    private Object end(VertexLabel label, List<?> keys) {
        if (label.idStrategy() != IdStrategy.PRIMARY_KEY) {
            return editor.vertexId(label.name(), keys);
        }
        List<Object> typed = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            typed.add(convert(label.property(label.primaryKeys().get(i)).orElseThrow(), keys.get(i)));
        }
        return editor.vertexId(label.name(), typed);
    }

    /** Những thuộc tính có giá trị. */
    private Map<String, Object> fields(Rule rule, Label label, SourceRow sourceRow) {
        Map<String, Object> values = new HashMap<>();
        rule.fields().forEach((name, column) -> {
            Object raw = mapping.value(column, sourceRow);
            Property property = label.property(name)
                    .orElseThrow(() -> bad("Loại '%s' không còn thuộc tính '%s'", label.name(), name));
            Object value = raw == null ? null : convert(property, raw);
            if (value != null) {
                values.put(name, value);
            }
        });
        return values;
    }

    private Object convert(Property property, Object raw) {
        if (property.single()) {
            return convert(property.dataType(), raw);
        }
        List<Object> values = itemsOf(raw).stream()
                .filter(Objects::nonNull)
                .map(item -> convert(property.dataType(), item))
                .toList();
        return values.isEmpty() ? null : values;
    }

    /** Các phần tử của một ô nhiều giá trị. Ô chữ thì cắt theo dấu ngăn cách đã khai báo. */
    private List<?> itemsOf(Object raw) {
        if (raw instanceof List<?> list) {
            return list;
        }
        if (raw instanceof String text) {
            return Arrays.stream(text.split(Pattern.quote(mapping.listSeparator())))
                    .map(String::strip)
                    .filter(item -> !item.isEmpty())
                    .toList();
        }
        return List.of(raw);
    }

    /** Đưa về dạng mà miền đỉnh và cạnh nhận. Không đổi được thì để nguyên, miền đó sẽ báo lỗi. */
    private Object convert(DataType type, Object raw) {
        return switch (type) {
            case TEXT -> SourceRow.text(raw);
            case DATE -> date(raw);
            case BOOLEAN ->
                raw instanceof Boolean
                        ? raw
                        : switch (SourceRow.text(raw).toLowerCase(Locale.ROOT)) {
                            case "true", "1", "yes", "y", "t", "có", "đúng" -> true;
                            case "false", "0", "no", "n", "f", "không", "sai" -> false;
                            default -> raw;
                        };
            case BYTE, INT, LONG, FLOAT, DOUBLE ->
                mapping.decimalComma() && raw instanceof String text
                        ? text.replace(".", "").replace(',', '.')
                        : raw;
            case UUID, BLOB -> raw;
        };
    }

    private Object date(Object raw) {
        boolean seconds = Mapping.EPOCH_SECONDS.equals(mapping.dateFormat());
        if (raw instanceof Number || seconds || Mapping.EPOCH_MILLIS.equals(mapping.dateFormat())) {
            try {
                long number = new BigDecimal(SourceRow.text(raw)).longValueExact();
                return LocalDateTime.ofInstant(
                        seconds ? Instant.ofEpochSecond(number) : Instant.ofEpochMilli(number), ZoneId.systemDefault());
            } catch (ArithmeticException | NumberFormatException | DateTimeException e) {
                throw bad("'%s' không phải là số giây hay số mili giây", raw);
            }
        }
        if (!(raw instanceof String text)) {
            return raw;
        }
        try {
            if (dates != null) {
                TemporalAccessor time = dates.parseBest(text, LocalDateTime::from, LocalDate::from);
                return time instanceof LocalDate day ? day.atStartOfDay() : time;
            }
            if (WITH_ZONE.matcher(text).matches()) {
                return OffsetDateTime.parse(text)
                        .atZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDateTime();
            }
            return text;
        } catch (DateTimeException e) {
            throw bad(
                    "'%s' không có trong lịch, hoặc không viết theo kiểu ngày giờ %s",
                    text, dates == null ? "có múi giờ" : mapping.dateFormat());
        }
    }
}
