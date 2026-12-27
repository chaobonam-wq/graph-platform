package vn.graphplatform.operations.web;

import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.shared.paging.Paging;
import vn.graphplatform.web.api.Audit;

/**
 * Tài liệu API theo chuẩn OpenAPI, cho người viết chương trình gọi tới máy chủ này. Tài liệu sinh từ chính mã nguồn nên
 * không bị cũ: tên việc lấy từ {@link Audit}, ai gọi được lấy từ {@link Allow}.
 */
@Configuration
class ApiDocs {
    private static final String TOKEN = "token";

    /** Các miền có địa chỉ API, theo thứ tự hiện ra. Tên hằng là tên thư mục chứa controller. */
    private enum Area {
        AUTH("Tài khoản và quyền"),
        CATALOG("Không gian và đồ thị"),
        SCHEMA("Cấu trúc đồ thị"),
        GRAPHDATA("Đỉnh và cạnh"),
        QUERY("Truy vấn"),
        ALGORITHM("Thuật toán"),
        INGEST("Nhập dữ liệu"),
        TASK("Tác vụ chạy nền"),
        AI("AI"),
        OPERATIONS("Vận hành");

        private final String title;

        Area(String title) {
            this.title = title;
        }

        static Area of(HandlerMethod handler) {
            return valueOf(
                    handler.getBeanType().getPackageName().split("\\.")[2].toUpperCase(Locale.ROOT));
        }
    }

    private static final Map<Class<? extends Annotation>, String> CALLERS = Map.ofEntries(
            Map.entry(Allow.Anyone.class, "ai cũng gọi được, kể cả khi chưa đăng nhập"),
            Map.entry(Allow.User.class, "mọi người có tài khoản"),
            Map.entry(Allow.SignedIn.class, "người đăng nhập bằng mật khẩu; API token không dùng được"),
            Map.entry(Allow.SuperAdmin.class, "quản trị hệ thống"),
            Map.entry(Allow.SpaceAdmin.class, "quản trị không gian"),
            Map.entry(Allow.SpaceMember.class, "người có mặt trong không gian"),
            Map.entry(Allow.SpaceWriter.class, "người ghi được vào ít nhất một đồ thị của không gian"),
            Map.entry(Allow.GraphReader.class, "người xem được đồ thị"),
            Map.entry(Allow.GraphWriter.class, "người ghi được vào đồ thị"),
            Map.entry(Allow.GraphRunner.class, "người được chạy truy vấn và thuật toán"),
            Map.entry(Allow.GraphKeeper.class, "người ghi và xóa được mọi loại trong đồ thị"));

    @Bean
    OpenAPI openApi() {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Paging.class);
        return new OpenAPI()
                .info(new Info().title("Nền tảng đồ thị").version("v1.3").description("""
                        Mọi câu trả lời có dạng `{"status", "data", "message", "path"}`; \
                        phần cần dùng nằm trong `data`. \
                        Chương trình gọi API bằng khóa tạo ở trang Hồ sơ, \
                        gửi trong tiêu đề `Authorization: Bearer <khóa>`."""))
                .tags(Arrays.stream(Area.values())
                        .map(area -> new Tag().name(area.title))
                        .toList())
                .components(new Components()
                        .addSecuritySchemes(
                                TOKEN,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")))
                .addSecurityItem(new SecurityRequirement().addList(TOKEN));
    }

    /** Dùng đúng bộ đọc ghi JSON của máy chủ, nên tên trường trong tài liệu giống hệt tên thật. */
    @Bean
    ModelResolver sameNames(JsonMapper json) {
        return new ModelResolver(json);
    }

    @Bean
    GlobalOperationCustomizer describe() {
        return (operation, handler) -> {
            Audit audit = handler.getMethodAnnotation(Audit.class);
            if (audit != null && !audit.value().isBlank()) {
                operation.setSummary(audit.value());
            }
            callers(handler).ifPresent(who -> operation.setDescription("Ai gọi được: " + who + "."));
            operation.setTags(List.of(Area.of(handler).title));
            if (Arrays.stream(handler.getMethodParameters())
                    .anyMatch(parameter -> parameter.getParameterType() == Paging.class)) {
                addPaging(operation);
            }
            return operation;
        };
    }

    private static Optional<String> callers(HandlerMethod handler) {
        return CALLERS.entrySet().stream()
                .filter(caller -> handler.hasMethodAnnotation(caller.getKey()))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    private static void addPaging(Operation operation) {
        operation.addParametersItem(new QueryParameter()
                .name("page_no")
                .description("Trang thứ mấy, tính từ 1")
                .schema(new IntegerSchema()));
        operation.addParametersItem(new QueryParameter()
                .name("page_size")
                .description("Số dòng mỗi trang, -1 là tất cả")
                .schema(new IntegerSchema()));
    }
}
