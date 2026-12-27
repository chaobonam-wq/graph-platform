package vn.graphplatform.schema.model;

/** Một thuộc tính được dùng trong một loại đỉnh hoặc loại cạnh. */
public record Property(
        String name, boolean nullable, PropertyKey.DataType dataType, PropertyKey.Cardinality cardinality) {
    public boolean single() {
        return cardinality == PropertyKey.Cardinality.SINGLE;
    }
}
