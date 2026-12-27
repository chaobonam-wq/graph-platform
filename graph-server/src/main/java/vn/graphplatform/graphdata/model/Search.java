package vn.graphplatform.graphdata.model;

import java.util.List;

/**
 * Tìm đỉnh hoặc cạnh thỏa mọi điều kiện.
 *
 * @param labels tên các loại cần tìm, rỗng là mọi loại
 */
public record Search(List<String> labels, List<Condition> conditions) {
    public static Search all() {
        return new Search(List.of(), List.of());
    }

    public static Search label(String label, Condition... conditions) {
        return new Search(List.of(label), List.of(conditions));
    }
}
