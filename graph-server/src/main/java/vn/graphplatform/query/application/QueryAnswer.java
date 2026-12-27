package vn.graphplatform.query.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.graphplatform.execution.session.DrawableGraph;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.graphdata.model.Edge;
import vn.graphplatform.graphdata.model.Element;
import vn.graphplatform.graphdata.model.GraphJson;
import vn.graphplatform.graphdata.model.Vertex;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Path;
import vn.graphplatform.query.model.QueryPlan;
import vn.graphplatform.schema.model.Values;

/** Gom kết quả của một câu, rồi trình bày thành ba dạng: hình, bảng và JSON. */
final class QueryAnswer implements QueryEngine.Output {
    /** Một dòng cũng có thể chứa danh sách rất dài, nên phải đếm cả những giá trị nằm bên trong. */
    private static final int VALUES = 200_000;

    private static final String RESULT = "Kết quả";

    private final LimitedGraphSession view;
    private final int limit;
    private final DrawableGraph drawableGraph;
    private final List<List<Object>> rows = new ArrayList<>();
    private List<String> columns;
    private QueryPlan plan;
    private int values;
    private boolean truncated;

    QueryAnswer(LimitedGraphSession view) {
        this.view = view;
        this.limit = view.results();
        this.drawableGraph = view.picture();
    }

    @Override
    public void columns(List<String> names) {
        columns = names;
    }

    @Override
    public boolean row(List<Object> row) {
        if (rows.size() == limit || values >= VALUES) {
            truncated = true;
            return false;
        }
        rows.add(row);
        row.forEach(this::collect);
        return true;
    }

    @Override
    public void plan(QueryPlan plan) {
        this.plan = plan;
    }

    /** Gọi khi câu đã chạy xong nhưng vẫn còn trong giao dịch, vì hình còn phải đọc thêm cạnh. */
    QueryAnswer finish() {
        drawableGraph.connect();
        return this;
    }

    /** Dạng giao diện đọc được. */
    Map<String, Object> view() {
        Map<String, Object> shown = new LinkedHashMap<>(drawableGraph.show());
        shown.put("table_view", columns == null ? table() : Map.of("header", columns, "rows", records()));
        shown.put("json_view", Map.of("data", json()));
        shown.put("result_truncated", truncated);
        shown.put("result_limit", limit);
        shown.put("threads", view.budget().threads());
        if (plan != null) {
            shown.put("plan_view", plan);
        }
        return shown;
    }

    /** Dạng lưu lại làm kết quả của tác vụ. */
    Map<String, Object> summary() {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("count", rows.size());
        shown.put("truncated", truncated);
        shown.put("data", json());
        if (plan != null) {
            shown.put("plan", plan);
        }
        return shown;
    }

    private List<?> json() {
        return columns == null ? rows.stream().map(row -> show(row.getFirst())).toList() : records();
    }

    private List<Map<String, Object>> records() {
        return rows.stream()
                .map(row -> {
                    Map<String, Object> record = new LinkedHashMap<>();
                    for (int i = 0; i < columns.size(); i++) {
                        record.put(columns.get(i), show(row.get(i)));
                    }
                    return record;
                })
                .toList();
    }

    /** Bảng cho kết quả không có tên cột: mọi dòng cùng là đỉnh, là cạnh hay là Map thì tách ra từng cột cho dễ đọc. */
    private Map<String, Object> table() {
        List<Object> items = rows.stream().map(List::getFirst).toList();
        if (!items.isEmpty()
                && (items.stream().allMatch(Vertex.class::isInstance)
                        || items.stream().allMatch(Edge.class::isInstance))) {
            return table(items.stream().map(item -> fields((Element) item)).toList());
        }
        if (!items.isEmpty() && items.stream().allMatch(Map.class::isInstance)) {
            return table(items.stream().map(item -> shown((Map<?, ?>) item)).toList());
        }
        return table(items.stream()
                .map(item -> {
                    Map<String, Object> record = new LinkedHashMap<>();
                    record.put(RESULT, item instanceof Path path ? text(path) : show(item));
                    return record;
                })
                .toList());
    }

    private static Map<String, Object> table(List<Map<String, Object>> records) {
        Set<String> header = new LinkedHashSet<>();
        records.forEach(record -> header.addAll(record.keySet()));
        return Map.of("header", header, "rows", records);
    }

    private static Map<String, Object> fields(Element element) {
        Map<String, Object> fields = new LinkedHashMap<>();
        if (element instanceof Edge edge) {
            fields.put("id", edge.id().toString());
            fields.put("label", edge.label());
            fields.put("source", Values.show(edge.source()));
            fields.put("target", Values.show(edge.target()));
        } else {
            fields.put("id", Values.show(element.id()));
            fields.put("label", element.label());
        }
        // Thuộc tính có thể trùng tên với các cột trên.
        element.properties()
                .forEach((name, value) ->
                        fields.put(fields.containsKey(name) ? "properties." + name : name, Values.show(value)));
        return fields;
    }

    private static String text(Path path) {
        StringBuilder text = new StringBuilder();
        Object before = null;
        for (Object step : path.steps()) {
            if (step instanceof Edge edge) {
                boolean forward =
                        !(before instanceof Vertex vertex) || edge.source().equals(vertex.id());
                text.append(forward ? " –" : " ←").append(edge.label()).append(forward ? "→ " : "– ");
            } else {
                if (before != null && !(before instanceof Edge)) {
                    text.append(" · ");
                }
                text.append(step instanceof Vertex vertex ? Values.show(vertex.id()) : show(step));
            }
            before = step;
        }
        return text.toString().strip();
    }

    private void collect(Object value) {
        if (++values > VALUES) {
            return;
        }
        switch (value) {
            case Vertex vertex -> drawableGraph.add(vertex);
            case Edge edge -> drawableGraph.add(edge);
            case Path path -> path.steps().forEach(this::collect);
            case Map<?, ?> map -> map.values().forEach(this::collect);
            case Collection<?> items -> items.forEach(this::collect);
            case null, default -> {}
        }
    }

    private static Object show(Object value) {
        return switch (value) {
            case Vertex vertex -> GraphJson.of(vertex);
            case Edge edge -> GraphJson.of(edge);
            case Path path -> path.steps().stream().map(QueryAnswer::show).toList();
            case Map<?, ?> map -> shown(map);
            case Collection<?> items -> items.stream().map(QueryAnswer::show).toList();
            case null, default -> Values.show(value);
        };
    }

    private static Map<String, Object> shown(Map<?, ?> map) {
        Map<String, Object> shown = new LinkedHashMap<>();
        map.forEach((key, value) -> shown.put(String.valueOf(key), show(value)));
        return shown;
    }
}
