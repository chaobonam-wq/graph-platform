package vn.graphplatform.ai.gateway.persistence;

import java.util.Optional;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.gateway.domain.AiOption;

/** Các lựa chọn chung về AI, mỗi dòng là một tên và một giá trị. */
public interface AiOptionRepository extends ListCrudRepository<AiOption, Long> {
    Optional<AiOption> findByName(String name);
}
