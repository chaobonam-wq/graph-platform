package vn.graphplatform.ai.extract.domain;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Mẫu để mô hình điền khi đọc văn bản và gợi ý cấu trúc đồ thị. Thứ tự các ô là có chủ ý: biết có những loại đỉnh nào
 * rồi mới nối được chúng.
 */
@JsonPropertyOrder({"vertices", "edges"})
public record SuggestedSchema(List<Kind> vertices, List<Link> edges) {
    /** Một loại đỉnh, {@code key} là thuộc tính để nhận ra từng đỉnh. */
    @JsonPropertyOrder({"name", "key", "fields"})
    public record Kind(String name, String key, List<Field> fields) {}

    /** Một loại cạnh. */
    @JsonPropertyOrder({"name", "from", "to", "fields"})
    public record Link(String name, String from, String to, List<Field> fields) {}

    /** Một thuộc tính. */
    public record Field(String name, String type) {}
}
