package vn.graphplatform.ai.gateway.persistence;

import java.util.Optional;
import org.springframework.data.repository.ListCrudRepository;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.ModelSetting;

/** Mô hình nào dùng cho việc nào, mỗi mục đích một dòng. */
public interface ModelSettingRepository extends ListCrudRepository<ModelSetting, Long> {
    Optional<ModelSetting> findByPurpose(ModelPurpose modelPurpose);
}
