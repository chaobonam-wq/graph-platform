package vn.graphplatform.ai.extract.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.extract.domain.ProposalItem;

/** Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt. */
public interface ProposalItemRepository extends ListCrudRepository<ProposalItem, Long> {
    /** Số mục của một đề xuất theo trạng thái. */
    record Count(long proposalId, ProposalItem.Status status, long items) {}

    List<ProposalItem> findByProposalIdOrderById(long proposalId);

    @Query("""
            select proposal_id, status, count(*) as items
            from proposal_item
            where proposal_id in (:proposals)
            group by proposal_id, status
            """)
    List<Count> count(Collection<Long> proposals);

    @Modifying
    @Query("update proposal_item set reviewer = '(đã xóa)' where reviewer = :username")
    void forget(String username);
}
