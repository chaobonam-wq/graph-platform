package vn.graphplatform.graphdata.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import vn.graphplatform.schema.model.Label;
import vn.graphplatform.schema.model.Property;

/**
 * Màn hình sửa đỉnh, cạnh cần biết thuộc tính nào bắt buộc, thuộc tính nào không sửa được. Tên trường viết kiểu
 * camelCase vì màn hình đọc như vậy.
 */
record LabelFieldsResponse(
        @JsonProperty("nullableProps") List<String> nullable,
        @JsonProperty("nonNullableProps") List<String> required,
        @JsonProperty("primaryKeys") List<String> keys) {
    public static LabelFieldsResponse of(Label label) {
        return new LabelFieldsResponse(
                label.properties().stream()
                        .filter(Property::nullable)
                        .map(Property::name)
                        .toList(),
                label.properties().stream()
                        .filter(property -> !property.nullable())
                        .map(Property::name)
                        .filter(name -> !label.keys().contains(name))
                        .toList(),
                label.keys());
    }
}
