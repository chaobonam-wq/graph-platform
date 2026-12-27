package vn.graphplatform.query.cypher.value;

import java.util.List;

/**
 * Một dòng đang đi qua các mệnh đề: tên biến và giá trị. Thêm biến là nối thêm một mắt xích, không chép lại cả dòng.
 */
public record Row(Row before, String name, Object value) {
    public static final Row EMPTY = new Row(null, null, null);

    public Row with(String name, Object value) {
        return new Row(this, name, value);
    }

    public boolean has(String wanted) {
        return find(wanted) != null;
    }

    public Object get(String wanted) {
        Row found = find(wanted);
        if (found == null) {
            throw new IllegalStateException("Dòng không có biến " + wanted);
        }
        return found.value;
    }

    /** Chỉ giữ những biến này. */
    public Row only(List<String> names) {
        Row only = EMPTY;
        for (String wanted : names) {
            only = only.with(wanted, get(wanted));
        }
        return only;
    }

    /** Khóa để biết hai dòng có cùng giá trị ở những biến này không. */
    public Object key(List<String> names) {
        return names.stream().map(wanted -> CypherValues.key(get(wanted))).toList();
    }

    private Row find(String wanted) {
        for (Row row = this; row.before != null; row = row.before) {
            if (row.name.equals(wanted)) {
                return row;
            }
        }
        return null;
    }
}
