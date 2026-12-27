package vn.graphplatform.auth.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.AddressService;
import vn.graphplatform.auth.application.PermissionEvaluator;
import vn.graphplatform.auth.application.TokenService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.ErrorAnswers;

/**
 * Hai lớp canh cửa. Ở đây chặn người chưa đăng nhập khỏi mọi API; sau đó từng hàm trong controller nói rõ ai được gọi,
 * bằng các nhãn trong {@link Allow}.
 */
@Configuration
@EnableMethodSecurity(proxyTargetClass = true)
class SecurityConfig {
    @Bean
    SecurityFilterChain security(
            HttpSecurity http,
            SecurityContextRepository contexts,
            JsonMapper json,
            AddressService addresses,
            TokenService tokens,
            AccountService accounts,
            PermissionEvaluator permissions,
            ObjectProvider<ExternalLogin> outside)
            throws Exception {
        ExternalLogin company = outside.getIfAvailable();
        if (company != null) {
            company.addTo(http);
        }
        AccessFilter.Refusal refusal = (request, response, status, message) ->
                answer(response, ErrorAnswers.of(status, message, request), json);
        return http.authorizeHttpRequests(rules -> rules.requestMatchers(
                                ApiPaths.ROOT + "/config",
                                ApiPaths.ROOT + "/auth/login",
                                ApiPaths.ROOT + "/auth/status",
                                ApiPaths.ROOT + "/auth/logout",
                                "/actuator/health/**")
                        .permitAll()
                        .requestMatchers("/actuator/**")
                        .access((user, context) -> new AuthorizationDecision(permissions.superAdmin()))
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                // Cookie phiên là SameSite=Strict nên trang web khác không gửi kèm được, không cần thêm mã CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(context -> context.securityContextRepository(contexts))
                .addFilterAfter(
                        new AccessFilter(addresses, tokens, accounts, company, refusal),
                        SecurityContextHolderFilter.class)
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, e) -> refusal.answer(
                                request, response, HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập hoặc phiên đã hết hạn"))
                        .accessDeniedHandler((request, response, e) -> refusal.answer(
                                request, response, HttpStatus.FORBIDDEN, "Bạn không có quyền làm việc này")))
                .build();
    }

    private static void answer(HttpServletResponse response, ResponseEntity<Object> answer, JsonMapper json)
            throws IOException {
        response.setStatus(answer.getStatusCode().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(answer.getBody()));
    }

    @Bean
    SecurityContextRepository contexts() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    AuthenticationManager authentication(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    PasswordEncoder encoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
