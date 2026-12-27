package vn.graphplatform.algorithm.olap.embedding;

import java.util.HashMap;
import java.util.Map;
import vn.graphplatform.schema.model.Property;
import vn.graphplatform.schema.model.PropertyKey.DataType;

/**
 * Giá trị của một thuộc tính chỉ có vài lựa chọn, như giới tính hay nghề nghiệp, của mọi đỉnh cùng loại. Mỗi lựa chọn
 * được đánh một số, 0 là không có.
 */
final class CategoryColumn {
    /** Nhiều lựa chọn hơn thế này thì là tên, địa chỉ hay ghi chú, có trùng nhau cũng không nói lên điều gì. */
    private static final int MOST = 30;

    final String property;
    final byte[] codes;
    private final Map<Object, Byte> known = new HashMap<>();

    CategoryColumn(String property, int size) {
        this.property = property;
        this.codes = new byte[size];
    }

    static boolean fits(Property property) {
        return property.single() && (property.dataType() == DataType.TEXT || property.dataType() == DataType.BOOLEAN);
    }

    void set(int at, Object value) {
        if (value != null && known.size() <= MOST) {
            codes[at] = known.computeIfAbsent(value, _ -> (byte) (known.size() + 1));
        }
    }

    boolean useful() {
        return known.size() > 1 && known.size() <= MOST;
    }
}
