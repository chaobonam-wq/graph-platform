package vn.graphplatform.ai.gateway.web;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.ai.gateway.application.AiOptions;
import vn.graphplatform.ai.gateway.application.ModelSettings;
import vn.graphplatform.ai.gateway.application.ModelSettings.Form;
import vn.graphplatform.ai.gateway.domain.ModelPurpose;
import vn.graphplatform.ai.gateway.domain.ModelSetting;
import vn.graphplatform.ai.gateway.domain.Prompt;
import vn.graphplatform.ai.gateway.integration.AiGateway;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Cấu hình AI của cả máy chủ. Khóa dịch vụ chỉ nhận vào, không bao giờ trả ra. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/settings/ai")
class AiSettingController {
    private final ModelSettings settings;
    private final AiOptions options;
    private final AiGateway aiGateway;

    AiSettingController(ModelSettings settings, AiOptions options, AiGateway aiGateway) {
        this.settings = settings;
        this.options = options;
        this.aiGateway = aiGateway;
    }

    record PromptForm(String content) {}

    record McpForm(boolean open) {}

    @Allow.SuperAdmin
    @GetMapping
    Object get() {
        return Map.of(
                "models",
                settings.all().stream().map(AiSettingController::view).toList(),
                "prompts",
                Arrays.stream(Prompt.values()).map(this::view).toList(),
                "mcp",
                options.mcp());
    }

    @Audit("Đổi mô hình AI")
    @Allow.SuperAdmin
    @PutMapping("/models/{purpose}")
    Object save(@PathVariable ModelPurpose purpose, @RequestBody Form form) {
        return view(settings.save(purpose, form));
    }

    @Audit("Bỏ mô hình AI")
    @Allow.SuperAdmin
    @DeleteMapping("/models/{purpose}")
    void delete(@PathVariable ModelPurpose purpose) {
        settings.delete(purpose);
    }

    /** Gọi thử một cấu hình chưa lưu. */
    @Audit("Thử mô hình AI")
    @Allow.SuperAdmin
    @PostMapping("/models/{purpose}/test")
    Object test(@PathVariable ModelPurpose purpose, @RequestBody Form form) {
        return aiGateway.trial(settings.draft(purpose, form));
    }

    @Audit("Sửa lời dặn cho AI")
    @Allow.SuperAdmin
    @PutMapping("/prompts/{prompt}")
    Object prompt(@PathVariable Prompt prompt, @RequestBody PromptForm form) {
        options.customize(prompt, form.content());
        return view(prompt);
    }

    @Audit("Bật tắt máy chủ MCP")
    @Allow.SuperAdmin
    @PutMapping("/mcp")
    void mcp(@RequestBody McpForm form) {
        options.mcp(form.open());
    }

    private static Map<String, Object> view(ModelSetting setting) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("purpose", setting.purpose());
        view.put("provider", setting.provider());
        view.put("base_url", setting.baseUrl());
        view.put("model", setting.model());
        view.put("has_key", setting.secret() != null);
        view.put("enabled", setting.enabled());
        view.put("share_data", setting.shareData());
        view.put("updated_by", setting.updatedBy());
        view.put("updated_at", setting.updatedAt());
        return view;
    }

    private Map<String, Object> view(Prompt prompt) {
        return Map.of(
                "name",
                prompt,
                "title",
                prompt.title(),
                "content",
                options.prompt(prompt),
                "customized",
                options.customized(prompt).isPresent());
    }
}
