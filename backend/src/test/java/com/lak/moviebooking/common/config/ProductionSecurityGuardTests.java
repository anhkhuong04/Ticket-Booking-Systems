package com.lak.moviebooking.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.jdbc.core.JdbcTemplate;

class ProductionSecurityGuardTests {
    @Configuration(proxyBeanMethods=false)
    @ComponentScan(basePackages="com.lak.moviebooking.common.config",useDefaultFilters=false,
            includeFilters=@ComponentScan.Filter(type=FilterType.REGEX,pattern=".*ProductionSecurityGuard"))
    static class GuardConfiguration { }

    private ApplicationContextRunner production(boolean privileged) {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(),eq(Boolean.class))).thenReturn(privileged);
        when(jdbc.queryForObject(eq(ProductionSecurityGuard.MIGRATOR_MEMBERSHIP),eq(Boolean.class),eq("lak_migrator"))).thenReturn(privileged);
        return new ApplicationContextRunner().withUserConfiguration(GuardConfiguration.class)
                .withBean(JdbcTemplate.class,()->jdbc)
                .withInitializer(c -> c.getEnvironment().setActiveProfiles("prod"))
                .withPropertyValues("app.auth.cookie-secure=true","app.cors.allowed-origins=https://lak.example",
                        "app.auth.jwt-hmac-secret=production-jwt-signing-key-with-characters-12345",
                        "app.ticketing.qr-signing-secret=production-qr-signing-key-with-characters-67890",
                        "app.payment.sandbox.webhook-secret=production-webhook-key-with-characters-54321",
                        "app.payment.sandbox.checkout-base-url=https://payments.example/checkout",
                        "app.auth.password-reset-url=https://lak.example/reset-password",
                        "spring.datasource.username=lak_runtime","spring.flyway.user=lak_migrator",
                        "logging.level.root=INFO","app.media.cloudinary.enabled=false");
    }

    @Test void rejectsInsecureProductionCookies() {
        production(false).withPropertyValues("app.auth.cookie-secure=false").run(c -> assertThat(c).hasFailed());
    }
    @Test void rejectsHttpOriginsAndDevelopmentSecrets() {
        production(false).withPropertyValues("app.cors.allowed-origins=http://localhost:5173").run(c -> assertThat(c).hasFailed());
        production(false).withPropertyValues("app.payment.sandbox.webhook-secret=local-development-secret-must-be-replaced").run(c -> assertThat(c).hasFailed());
    }
    @Test void rejectsDatabaseOwnerOrMutationPrivilegesOnAuditEvidence() {
        production(true).run(c -> assertThat(c).hasFailed());
    }
    @Test void rejectsDebugLoggingAndSharedMigrationCredentials() {
        production(false).withPropertyValues("logging.level.root=DEBUG").run(c -> assertThat(c).hasFailed());
        production(false).withPropertyValues("spring.flyway.user=lak_runtime").run(c -> assertThat(c).hasFailed());
    }
    @Test void acceptsExplicitSecureConfigurationWithRestrictedRuntimeRole() {
        production(false).run(c -> assertThat(c).hasNotFailed());
    }
    @Test void rejectsRepeatedKeysWithoutEchoingSecretsInTheException() {
        String key="never-print-production-secret-characters-12345";
        production(false).withPropertyValues("app.auth.jwt-hmac-secret="+key,"app.ticketing.qr-signing-secret="+key)
                .run(c -> {
                    assertThat(c).hasFailed();
                    var output=new java.io.StringWriter();
                    c.getStartupFailure().printStackTrace(new java.io.PrintWriter(output));
                    assertThat(output.toString()).doesNotContain(key).contains("Production security configuration");
                });
    }
    @Test void rejectsVerbosePackageLoggingThatCouldExposeRequestBodies() {
        production(false).withPropertyValues("logging.level.org.springframework.web=TRACE").run(c -> assertThat(c).hasFailed());
    }
}
