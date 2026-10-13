package com.lak.moviebooking.common.config;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.env.MockEnvironment;
class ProductionDatabaseRoleIT extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;

    @Test void rejectsNonInheritedMembershipInASeparateSchemaOwner() throws Exception {
        String runtime=roleName(), schemaOwner=roleName();
        String previousOwner=jdbc.queryForObject("SELECT quote_ident(pg_get_userbyid(nspowner)) FROM pg_namespace WHERE nspname='public'",String.class);
        String migrator=jdbc.queryForObject("SELECT current_user",String.class);
        jdbc.execute("CREATE ROLE "+runtime+" NOINHERIT");
        jdbc.execute("CREATE ROLE "+schemaOwner+" NOINHERIT");
        try {
            jdbc.execute("GRANT USAGE ON SCHEMA public TO "+runtime);
            jdbc.execute("GRANT SELECT,INSERT ON audit_logs TO "+runtime);
            jdbc.execute("ALTER SCHEMA public OWNER TO "+schemaOwner);
            jdbc.execute("GRANT "+schemaOwner+" TO "+runtime);
            withRuntime(runtime,limited -> {
                assertThat(limited.queryForObject("SELECT has_schema_privilege(current_user,'public','CREATE')",Boolean.class)).isFalse();
                assertThatThrownBy(() -> guard(limited,runtime,migrator).afterSingletonsInstantiated())
                        .isInstanceOf(IllegalStateException.class).hasMessageContaining("Production security");
            });
        } finally {
            jdbc.execute("ALTER SCHEMA public OWNER TO "+previousOwner);
            jdbc.execute("DROP OWNED BY "+runtime);
            jdbc.execute("DROP ROLE "+runtime);
            jdbc.execute("DROP ROLE "+schemaOwner);
        }
    }

    @Test void rejectsNonInheritedMembershipInConfiguredMigrationRole() throws Exception {
        String runtime=roleName(), migrator=roleName();
        jdbc.execute("CREATE ROLE "+runtime+" NOINHERIT");
        jdbc.execute("CREATE ROLE "+migrator+" NOINHERIT");
        try {
            jdbc.execute("GRANT USAGE ON SCHEMA public TO "+runtime);
            jdbc.execute("GRANT SELECT,INSERT ON audit_logs TO "+runtime);
            jdbc.execute("GRANT "+migrator+" TO "+runtime);
            withRuntime(runtime,limited -> assertThatThrownBy(() -> guard(limited,runtime,migrator).afterSingletonsInstantiated())
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("Production security"));
        } finally {
            jdbc.execute("DROP OWNED BY "+runtime);
            jdbc.execute("DROP ROLE "+runtime);
            jdbc.execute("DROP ROLE "+migrator);
        }
    }

    private String roleName() { return "guard_test_"+java.util.UUID.randomUUID().toString().replace("-",""); }
    private void withRuntime(String role,java.util.function.Consumer<JdbcTemplate> action) throws Exception {
        try(var connection=jdbc.getDataSource().getConnection()) {
            var limited=new JdbcTemplate(new SingleConnectionDataSource(connection,true));
            try { limited.execute("SET ROLE "+role); action.accept(limited); }
            finally { limited.execute("RESET ROLE"); }
        }
    }
    private ProductionSecurityGuard guard(JdbcTemplate limited,String runtime,String migrator) {
        var environment=new MockEnvironment()
                .withProperty("app.auth.cookie-secure","true")
                .withProperty("app.cors.allowed-origins","https://lak.example")
                .withProperty("app.auth.jwt-hmac-secret","production-jwt-signing-key-with-characters-12345")
                .withProperty("app.ticketing.qr-signing-secret","production-qr-signing-key-with-characters-67890")
                .withProperty("app.payment.sandbox.webhook-secret","production-webhook-key-with-characters-54321")
                .withProperty("app.payment.sandbox.checkout-base-url","https://payments.example/checkout")
                .withProperty("app.auth.password-reset-url","https://lak.example/reset-password")
                .withProperty("logging.level.root","INFO")
                .withProperty("spring.datasource.username",runtime).withProperty("spring.flyway.user",migrator);
        return new ProductionSecurityGuard(environment,limited);
    }
    @Test void detectsOwnerPrivilegesAndAcceptsRestrictedRoleWithoutMigrationMembership() throws Exception {
        assertThat(jdbc.queryForObject(ProductionSecurityGuard.PRIVILEGED_RUNTIME,Boolean.class)).isTrue();
        String role="runtime_test_"+java.util.UUID.randomUUID().toString().replace("-","");
        String owner=jdbc.queryForObject("SELECT quote_ident(current_user)",String.class);
        jdbc.execute("CREATE ROLE "+role+" NOINHERIT NOSUPERUSER NOCREATEDB NOCREATEROLE");
        jdbc.execute("GRANT USAGE ON SCHEMA public TO "+role);
        jdbc.execute("GRANT SELECT,INSERT ON audit_logs TO "+role);
        try {
            try(var connection=jdbc.getDataSource().getConnection()) {
                var limited=new JdbcTemplate(new SingleConnectionDataSource(connection,true));
                try {
                    limited.execute("SET ROLE "+role);
                    assertThat(limited.queryForObject(ProductionSecurityGuard.PRIVILEGED_RUNTIME,Boolean.class)).isFalse();
                } finally { limited.execute("RESET ROLE"); }
            }
            jdbc.execute("GRANT "+owner+" TO "+role);
            try(var connection=jdbc.getDataSource().getConnection()) {
                var limited=new JdbcTemplate(new SingleConnectionDataSource(connection,true));
                try {
                    limited.execute("SET ROLE "+role);
                    assertThat(limited.queryForObject(ProductionSecurityGuard.PRIVILEGED_RUNTIME,Boolean.class)).isTrue();
                } finally { limited.execute("RESET ROLE"); }
            }
        } finally {
            jdbc.execute("DROP OWNED BY "+role);
            jdbc.execute("DROP ROLE "+role);
        }
    }
}
