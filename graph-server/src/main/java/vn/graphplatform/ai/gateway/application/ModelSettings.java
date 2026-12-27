package vn.graphplatform.ai.gateway.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.ModelSetting;
import vn.graphplatform.ai.gateway.domain.Provider;
import vn.graphplatform.ai.gateway.persistence.ModelSettingRepository;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.shared.security.Secrets;

/** Mô hình nào dùng cho việc gì. */
@Service
public class ModelSettings {
    /** @param key null là giữ khóa đang lưu, chữ trống là bỏ khóa */
    public record Form(
            Provider provider, String baseUrl, String model, String key, boolean enabled, boolean shareData) {}

    private final ModelSettingRepository settings;
    private final Secrets secrets;

    ModelSettings(ModelSettingRepository settings, Secrets secrets) {
        this.settings = settings;
        this.secrets = secrets;
    }

    public List<ModelSetting> all() {
        return settings.findAll();
    }

    /** Mô hình sẽ làm việc này, hoặc rỗng nếu chưa có hay chưa bật. */
    public Optional<ModelSetting> find(ModelPurpose modelPurpose) {
        Optional<ModelSetting> own = settings.findByPurpose(modelPurpose);
        // Đã khai báo riêng mà đang tắt nghĩa là quản trị viên không muốn việc này chạy, nên không lấy mô hình khác
        // thay vào.
        if (own.isEmpty() && modelPurpose != ModelPurpose.EMBEDDING) {
            own = settings.findByPurpose(ModelPurpose.CHAT);
        }
        return own.filter(ModelSetting::enabled);
    }

    /** Khóa dịch vụ, chữ trống nếu dịch vụ không cần khóa. */
    public String key(ModelSetting setting) {
        return setting.secret() == null ? "" : secrets.open(setting.secret());
    }

    @Transactional
    public ModelSetting save(ModelPurpose modelPurpose, Form form) {
        return settings.save(draft(modelPurpose, form));
    }

    public void delete(ModelPurpose modelPurpose) {
        settings.delete(settings.findByPurpose(modelPurpose)
                .orElseThrow(() -> missing("Chưa có mô hình riêng để %s", modelPurpose.title())));
    }

    /** Kiểm tra những gì người dùng nhập, trả về dòng sẽ được lưu. */
    public ModelSetting draft(ModelPurpose modelPurpose, Form form) {
        check(form.provider() != null, "Chưa chọn loại dịch vụ");
        check(
                modelPurpose != ModelPurpose.EMBEDDING || form.provider() != Provider.ANTHROPIC,
                "Anthropic không có mô hình đổi chữ thành vector, hãy chọn dịch vụ khác cho việc tìm theo nghĩa");
        String address = address(form);
        String model = form.model() == null ? "" : form.model().strip();
        check(!model.isEmpty(), "Chưa nhập tên mô hình");
        check(model.length() <= 200, "Tên mô hình dài tối đa 200 ký tự");
        ModelSetting old = settings.findByPurpose(modelPurpose).orElse(null);
        String secret = old == null ? null : old.secret();
        if (form.key() != null) {
            String key = form.key().strip();
            check(
                    key.chars().allMatch(c -> c > ' ' && c < 127),
                    "Khóa dịch vụ chỉ gồm chữ không dấu, số và ký hiệu, hãy chép lại");
            secret = key.isEmpty() ? null : secrets.lock(key);
        } else if (secret != null && form.provider() == Provider.OLLAMA && old.provider() != Provider.OLLAMA) {
            // Ollama không cần khóa, nên bỏ khóa của dịch vụ cũ chứ không bắt nhập lại, và cũng không gửi nó đi đâu.
            secret = null;
        } else if (secret != null) {
            // Đổi địa chỉ mà vẫn dùng khóa đang lưu thì khóa sẽ bị gửi tới một nơi khác.
            check(
                    old.provider() == form.provider() && old.baseUrl().equals(address),
                    "Đã đổi dịch vụ hoặc địa chỉ, hãy nhập lại khóa");
        }
        check(form.provider() != Provider.ANTHROPIC || secret != null, "Anthropic cần có khóa dịch vụ");
        return new ModelSetting(
                old == null ? null : old.id(),
                modelPurpose,
                form.provider(),
                address,
                model,
                secret,
                form.enabled(),
                form.shareData(),
                CurrentUser.name(),
                LocalDateTime.now());
    }

    private static String address(Form form) {
        if (form.baseUrl() == null || form.baseUrl().isBlank()) {
            return form.provider().address();
        }
        String address = form.baseUrl().strip().replaceAll("/+$", "");
        try {
            URI uri = new URI(address);
            boolean web = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
            if (web
                    && uri.getHost() != null
                    && uri.getRawUserInfo() == null
                    && uri.getRawQuery() == null
                    && uri.getRawFragment() == null
                    && address.length() <= 500) {
                return address;
            }
        } catch (URISyntaxException e) {
            // Báo lỗi chung ở dưới.
        }
        throw bad("Địa chỉ dịch vụ phải có dạng http://máy:cổng/đường-dẫn hoặc https://…");
    }
}
