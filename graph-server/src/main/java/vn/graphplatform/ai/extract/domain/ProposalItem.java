package vn.graphplatform.ai.extract.domain;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.CurrentUser;

/**
 * Một đỉnh hoặc một cạnh được đề xuất.
 *
 * @param name tên của đỉnh; với loại đỉnh do người dùng tự đặt ID thì đây cũng là ID. Cạnh thì để trống
 * @param properties các thuộc tính, dạng JSON. Giá trị sai kiểu vẫn được giữ nguyên để người duyệt thấy mà sửa
 * @param sourceItem mục là đỉnh nguồn, null nếu đây là đỉnh
 * @param quote câu trong văn bản cho thấy điều này
 * @param problem lỗi ở lần ghi gần nhất, null nếu không có
 * @param elementId ID trong đồ thị sau khi đã ghi. Mục còn chờ mà đã có ID này nghĩa là có một lần ghi chưa biết xong
 *     hay chưa, xem {@link #reserved}
 * @param reviewer người đã nhận hoặc loại mục này
 */
@Table
public record ProposalItem(
        @Id Long id,
        long proposalId,
        Kind kind,
        String label,
        String name,
        String properties,
        Long sourceItem,
        Long targetItem,
        String quote,
        String problem,
        Status status,
        String elementId,
        String reviewer,
        LocalDateTime updatedAt) {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    enum Kind {
        VERTEX,
        EDGE
    }

    /** Người dùng đã quyết định thế nào về mục này. Chỉ mục được chấp nhận mới đi vào đồ thị. */
    public enum Status {
        PENDING,
        ACCEPTED,
        REJECTED
    }

    static ProposalItem vertex(long proposal, String label, String name, Map<String, Object> values, String quote) {
        return new ProposalItem(
                null,
                proposal,
                Kind.VERTEX,
                label,
                name,
                JSON.writeValueAsString(values),
                null,
                null,
                quote,
                null,
                Status.PENDING,
                null,
                null,
                LocalDateTime.now());
    }

    static ProposalItem edge(
            long proposal, String label, long source, long target, Map<String, Object> values, String quote) {
        return new ProposalItem(
                null,
                proposal,
                Kind.EDGE,
                label,
                "",
                JSON.writeValueAsString(values),
                source,
                target,
                quote,
                null,
                Status.PENDING,
                null,
                null,
                LocalDateTime.now());
    }

    public boolean isVertex() {
        return kind == Kind.VERTEX;
    }

    public boolean pending() {
        return status == Status.PENDING;
    }

    public Map<String, Object> values() {
        return JSON.readValue(properties, new TypeReference<LinkedHashMap<String, Object>>() {});
    }

    public ProposalItem with(String name, Map<String, Object> values) {
        return new ProposalItem(
                id,
                proposalId,
                kind,
                label,
                name,
                JSON.writeValueAsString(values),
                sourceItem,
                targetItem,
                quote,
                null,
                status,
                elementId,
                reviewer,
                LocalDateTime.now());
    }

    /**
     * Cấp trước ID cho đỉnh thuộc loại tự sinh ID, và cất lại trước khi ghi đồ thị (Write-Ahead Intent). Đồ thị và SQL
     * không chung giao dịch, nên nếu máy tắt ở giữa thì nhờ ID này mà lần duyệt sau biết đỉnh đã ghi hay chưa.
     */
    public ProposalItem reserved(String elementId) {
        return new ProposalItem(
                id,
                proposalId,
                kind,
                label,
                name,
                properties,
                sourceItem,
                targetItem,
                quote,
                problem,
                status,
                elementId,
                reviewer,
                updatedAt);
    }

    public ProposalItem accepted(String elementId) {
        return new ProposalItem(
                id,
                proposalId,
                kind,
                label,
                name,
                properties,
                sourceItem,
                targetItem,
                quote,
                null,
                Status.ACCEPTED,
                elementId,
                CurrentUser.name(),
                LocalDateTime.now());
    }

    public ProposalItem failed(String problem) {
        return new ProposalItem(
                id,
                proposalId,
                kind,
                label,
                name,
                properties,
                sourceItem,
                targetItem,
                quote,
                problem,
                status,
                elementId,
                reviewer,
                LocalDateTime.now());
    }

    public ProposalItem rejected(boolean reject) {
        return new ProposalItem(
                id,
                proposalId,
                kind,
                label,
                name,
                properties,
                sourceItem,
                targetItem,
                quote,
                problem,
                reject ? Status.REJECTED : Status.PENDING,
                elementId,
                reject ? CurrentUser.name() : null,
                LocalDateTime.now());
    }
}
