package vn.graphplatform.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.support.AppTest;
import vn.graphplatform.web.api.Audit;

@AppTest
class AllowTest {
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    private Map<RequestMappingInfo, HandlerMethod> ours() {
        return mappings.getHandlerMethods().entrySet().stream()
                .filter(entry -> entry.getValue().getBeanType().getName().startsWith("vn.graphplatform"))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Test
    @DisplayName("AUT-15: mỗi địa chỉ API nói rõ ai được gọi, và chỉ nói một lần")
    void everyAddressIsGuarded() {
        List<Class<?>> labels = List.of(Allow.class.getDeclaredClasses());
        assertThat(ours()).hasSizeGreaterThan(80);
        List<String> wrong = new ArrayList<>();
        ours().forEach((address, method) -> {
            List<Class<? extends Annotation>> mine = Arrays.stream(
                            method.getMethod().getDeclaredAnnotations())
                    .<Class<? extends Annotation>>map(Annotation::annotationType)
                    .filter(labels::contains)
                    .toList();
            if (mine.size() != 1) {
                wrong.add(address + " có " + mine.size() + " nhãn");
            } else {
                String label = mine.getFirst().getSimpleName();
                String path = address.toString();
                if (label.startsWith("Graph") && !path.contains("{graph}")
                        || label.startsWith("Space") && !path.contains("{space}")) {
                    wrong.add(address + " không có tên mà nhãn " + label + " cần");
                }
                // Đã nằm dưới một đồ thị hay một không gian thì phải hỏi quyền ở đó, không được mở cho mọi người.
                if ((path.contains("{graph}") || path.contains("{space}"))
                        && List.of("Anyone", "User", "SignedIn").contains(label)) {
                    wrong.add(address + " quá rộng");
                }
            }
        });
        assertThat(wrong).isEmpty();
    }

    @Test
    @DisplayName("OPS-3: mọi địa chỉ làm thay đổi thứ gì đó đều có tên để ghi nhật ký")
    void everyChangeIsNamed() {
        List<String> wrong = new ArrayList<>();
        ours().forEach((address, method) -> {
            boolean reads = address.getMethodsCondition().getMethods().equals(java.util.Set.of(RequestMethod.GET));
            if (reads == method.hasMethodAnnotation(Audit.class)) {
                wrong.add(address.toString());
            }
        });
        assertThat(wrong).isEmpty();
    }
}
