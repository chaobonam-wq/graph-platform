package vn.graphplatform.ai.extract.domain;

import java.util.List;

/**
 * Mẫu để mô hình điền những gì tìm thấy trong một đoạn văn bản. Tên trường cũng là lời dặn cho mô hình, đừng đổi tùy
 * tiện.
 */
public record ExtractionResult(List<Entity> entities, List<Relation> relations) {
    /** @param name tên để cạnh nhắc tới, và để người duyệt nhận ra */
    public record Entity(String label, String name, List<Value> values, String quote) {}

    /** @param from tên của đỉnh nguồn, như ở {@link Entity#name} */
    public record Relation(String label, String from, String to, List<Value> values, String quote) {}

    /** Một thuộc tính, luôn viết thành chữ. */
    public record Value(String name, String value) {}
}
