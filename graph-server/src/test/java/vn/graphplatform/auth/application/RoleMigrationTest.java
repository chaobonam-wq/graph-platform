package vn.graphplatform.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import vn.graphplatform.auth.domain.Role;
import vn.graphplatform.auth.model.Grant;
import vn.graphplatform.auth.persistence.RoleRepository;

/** Vai trò tạo từ thời còn nói theo giao thức của HugeGraph, sau khi nâng cấp thì vẫn sửa được như vai trò thường. */
class RoleMigrationTest {
    private static final String DATABASE =
            "jdbc:h2:mem:nang-cap;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    @EnableJdbcRepositories(basePackageClasses = RoleRepository.class)
    static class Setup extends AbstractJdbcConfiguration {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(DATABASE, "sa", "");
        }

        @Bean
        NamedParameterJdbcTemplate jdbcTemplate(DataSource database) {
            return new NamedParameterJdbcTemplate(database);
        }

        @Bean
        JdbcTransactionManager transactionManager(DataSource database) {
            return new JdbcTransactionManager(database);
        }
    }

    private static void upgrade(DataSource database, String version) {
        Flyway.configure().dataSource(database).target(version).load().migrate();
    }

    @Test
    @DisplayName("AUT-8: nâng cấp từ bản cũ, vai trò có hai dòng trên cùng một đồ thị thì giữ nguyên cả hai, và "
            + "sửa mỗi phần mô tả vẫn lưu được")
    void keepsBothLines() {
        DataSource database = new DriverManagerDataSource(DATABASE, "sa", "");
        JdbcClient sql = JdbcClient.create(database);
        upgrade(database, "10");
        sql.sql("insert into role (space, name, description, managed) values ('DEFAULT', 'cu', '', true)")
                .update();
        for (String line : List.of("false, null", "true, '[\"Person\"]'")) {
            sql.sql("insert into role_grant (role_id, graph, can_write, can_delete, can_execute, "
                            + "vertex_labels) select id, 'g', "
                            + line.replace(", ", ", false, true, ") + " from role where name = 'cu'")
                    .update();
        }
        upgrade(database, "13");

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(Setup.class)) {
            RoleService roles = new RoleService(context.getBean(RoleRepository.class));
            Role old = roles.list("DEFAULT").stream()
                    .filter(role -> role.name().equals("cu"))
                    .findFirst()
                    .orElseThrow();
            Grant read = Grant.of("g", false, false, true, null, null);
            Grant write = Grant.of("g", true, false, true, Set.of("Person"), null);
            assertThat(old.grants()).containsExactlyInAnyOrder(read, write);
            roles.save(
                    "DEFAULT",
                    old.id(),
                    "cu",
                    "Đã xem lại",
                    old.grants().stream().map(Grant::form).toList());
            assertThat(roles.list("DEFAULT"))
                    .filteredOn(role -> role.name().equals("cu"))
                    .singleElement()
                    .satisfies(role -> {
                        assertThat(role.description()).isEqualTo("Đã xem lại");
                        assertThat(role.grants()).containsExactlyInAnyOrder(read, write);
                    });
        }
    }
}
