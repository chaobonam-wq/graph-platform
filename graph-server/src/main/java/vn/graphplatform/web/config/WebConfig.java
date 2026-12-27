package vn.graphplatform.web.config;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

/** Cách viết thời gian trong JSON, cách đọc tham số phân trang và chỗ lấy file giao diện. */
@Configuration
class WebConfig implements WebMvcConfigurer {
    private final Path ui;

    /** Nhận chữ rồi tự đổi sang Path, vì Spring sẽ đi tìm đường dẫn tương đối bên trong ứng dụng web. */
    WebConfig(@Value("${graph.ui.directory}") String ui) {
        this.ui = Path.of(ui).toAbsolutePath().normalize();
    }

    @Bean
    JsonMapperBuilderCustomizer json() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(
                LocalDateTime.class, new LocalDateTimeSerializer(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        // Tên loại phải gửi bằng chữ: nhận cả số thì một mẫu gửi nhầm vẫn được lưu, nhưng thành loại khác.
        return builder -> builder.addModule(module).enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new PagingArgument());
    }

    /** Phần phục vụ file bỏ qua địa chỉ trống, nên trang chủ phải chỉ rõ. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    /**
     * File trong {@code assets} mang mã băm trong tên, nội dung đổi thì tên đổi, nên trình duyệt được giữ mãi. Trang
     * chính thì lần nào cũng phải hỏi lại, vì nó là nơi chỉ ra tên file mới sau khi nâng cấp.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(ui.resolve("assets").toUri().toString())
                .setCacheControl(
                        CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registry.addResourceHandler("/**")
                .addResourceLocations(ui.toUri().toString())
                .setCacheControl(CacheControl.noCache())
                .resourceChain(false)
                .addResolver(new PathResourceResolver() {
                    /**
                     * Giao diện tự xử lý địa chỉ của các màn hình, nên địa chỉ không phải file thì trả về trang chính.
                     */
                    @Override
                    protected Resource getResource(String path, Resource location) throws IOException {
                        Resource file = super.getResource(path, location);
                        if (file != null) {
                            return file;
                        }
                        boolean screen = !path.startsWith("api/")
                                && !path.substring(path.lastIndexOf('/') + 1).contains(".");
                        return screen ? super.getResource("index.html", location) : null;
                    }
                });
    }
}
