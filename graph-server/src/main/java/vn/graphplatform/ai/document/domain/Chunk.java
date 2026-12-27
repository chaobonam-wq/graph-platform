package vn.graphplatform.ai.document.domain;

import java.nio.ByteBuffer;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Một đoạn của tài liệu, đủ ngắn để tìm cho trúng và để đưa vài đoạn vào một câu hỏi.
 *
 * @param seq số thứ tự trong tài liệu, từ 1
 * @param vector các số thực nối liền nhau, null nếu chưa tính
 * @param embeddedBy tên mô hình đã tính ra vector. Vector của hai mô hình khác nhau thì không so với nhau được
 */
@Table("document_chunk")
public record Chunk(@Id Long id, long documentId, int seq, String content, byte[] vector, String embeddedBy) {
    public static byte[] bytes(float[] vector) {
        ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES);
        buffer.asFloatBuffer().put(vector);
        return buffer.array();
    }

    public float[] floats() {
        float[] floats = new float[vector.length / Float.BYTES];
        ByteBuffer.wrap(vector).asFloatBuffer().get(floats);
        return floats;
    }
}
