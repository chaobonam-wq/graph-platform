package vn.graphplatform.schema.persistence;

import static vn.graphplatform.shared.error.DomainException.missing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.schema.domain.SchemaCounter;
import vn.graphplatform.schema.model.EdgeLabel;
import vn.graphplatform.schema.model.PropertyKey;
import vn.graphplatform.schema.model.Schema;
import vn.graphplatform.schema.model.VertexLabel;
import vn.graphplatform.schema.persistence.SchemaRow.Kind;

/**
 * Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng {@link SchemaRow}, phần khai báo viết bằng JSON. Mọi hàm
 * ghi ở đây chạy trong giao dịch của nơi gọi.
 */
@Component
public class SchemaStorage {
    /** Cách viết JSON trong SQL, tách khỏi cách viết JSON của API để đổi API không làm hỏng dữ liệu cũ. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final SchemaRowRepository rows;
    private final SchemaCounterRepository counters;
    private final JdbcAggregateTemplate jdbc;

    SchemaStorage(SchemaRowRepository rows, SchemaCounterRepository counters, JdbcAggregateTemplate jdbc) {
        this.rows = rows;
        this.counters = counters;
        this.jdbc = jdbc;
    }

    /** Schema của một đồ thị cùng bộ đếm số hiệu, đúng như đang nằm trong SQL. Cũng là dạng để chép đi nơi khác. */
    public record Stored(SchemaCounter counter, List<SchemaRow> rows) {
        /** @param version phiên bản của đồ thị vào lúc đọc những dòng này */
        public Schema toSchema(long version) {
            return SchemaStorage.toSchema(version, rows);
        }
    }

    public Stored load(long graphId) {
        SchemaCounter counter = counters.findById(graphId).orElseThrow(() -> missing("Đồ thị vừa bị xóa"));
        return new Stored(counter, rows.findByGraphIdOrderById(graphId));
    }

    /** Chỉ đọc các khai báo, không đọc bộ đếm. */
    public Schema loadSchema(long graphId, long version) {
        return toSchema(version, rows.findByGraphIdOrderById(graphId));
    }

    private static Schema toSchema(long version, List<SchemaRow> rows) {
        return new Schema(
                version,
                definitions(rows, Kind.PROPERTY, PropertyKey.class),
                definitions(rows, Kind.VERTEX, VertexLabel.class),
                definitions(rows, Kind.EDGE, EdgeLabel.class));
    }

    private static <T> List<T> definitions(List<SchemaRow> rows, Kind kind, Class<T> type) {
        return rows.stream()
                .filter(row -> row.kind() == kind)
                .map(row -> JSON.readValue(row.definition(), type))
                .toList();
    }

    /** Đồ thị mới: chưa khai báo gì, chưa cấp số hiệu nào. */
    public void create(long graphId) {
        insertCounter(new SchemaCounter(graphId, 0, 0, 0, 0));
    }

    /** Khóa của bảng này là số hiệu đồ thị có sẵn, nên phải nói rõ là thêm dòng mới. */
    private void insertCounter(SchemaCounter counter) {
        jdbc.insert(counter);
    }

    /** Chỉ ghi những dòng khác với {@code before}. */
    public void save(long graphId, Stored before, Schema schema, SchemaCounter counter) {
        Map<String, SchemaRow> old = new HashMap<>();
        for (SchemaRow row : before.rows()) {
            old.put(keyOf(row), row);
        }
        List<SchemaRow> changed = new ArrayList<>();
        for (SchemaRow row : rowsOf(graphId, schema)) {
            SchemaRow same = old.remove(keyOf(row));
            if (same == null) {
                changed.add(row);
            } else if (!same.definition().equals(row.definition())) {
                changed.add(row.withId(same.id()));
            }
        }
        rows.deleteAllById(old.values().stream().map(SchemaRow::id).toList());
        rows.saveAll(changed);
        if (!counter.equals(before.counter())) {
            counters.save(counter);
        }
    }

    private static String keyOf(SchemaRow row) {
        return row.kind() + " " + row.code();
    }

    private static List<SchemaRow> rowsOf(long graphId, Schema schema) {
        List<SchemaRow> all = new ArrayList<>();
        add(all, graphId, Kind.PROPERTY, schema.properties(), PropertyKey::id, PropertyKey::name);
        add(all, graphId, Kind.VERTEX, schema.everyVertexLabel(), VertexLabel::id, VertexLabel::name);
        add(all, graphId, Kind.EDGE, schema.everyEdgeLabel(), EdgeLabel::id, EdgeLabel::name);
        return all;
    }

    private static <T> void add(
            List<SchemaRow> all,
            long graphId,
            Kind kind,
            Collection<T> definitions,
            Function<T, Long> id,
            Function<T, String> name) {
        for (T definition : definitions) {
            String json = JSON.writeValueAsString(definition);
            all.add(new SchemaRow(null, graphId, kind, id.apply(definition), name.apply(definition), json));
        }
    }

    /** Chép {@code source} sang một đồ thị vừa tạo, giữ nguyên các số hiệu. */
    public void insertCopy(long graphId, Stored source) {
        insertRows(graphId, source);
        insertCounter(source.counter().of(graphId));
    }

    /** Thay toàn bộ schema của một đồ thị đang có. */
    public void replaceAll(long graphId, Stored source) {
        rows.deleteByGraph(graphId);
        insertRows(graphId, source);
        counters.save(source.counter().of(graphId));
    }

    private void insertRows(long graphId, Stored source) {
        rows.saveAll(source.rows().stream().map(row -> row.of(graphId)).toList());
    }

    /** Bộ đếm số hiệu được giữ nguyên, để số hiệu cũ không bao giờ quay lại. */
    public void clear(long graphId) {
        rows.deleteByGraph(graphId);
    }

    public void delete(long graphId) {
        rows.deleteByGraph(graphId);
        counters.deleteById(graphId);
    }

    /** Viết thành chữ để cất vào bản sao lưu, gồm cả các số hiệu vì đỉnh và cạnh trong kho ghi theo số hiệu. */
    public static String write(Stored stored) {
        return JSON.writeValueAsString(stored);
    }

    public static Stored read(String written) {
        return JSON.readValue(written, Stored.class);
    }
}
