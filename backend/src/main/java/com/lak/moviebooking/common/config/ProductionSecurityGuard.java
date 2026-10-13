package com.lak.moviebooking.common.config;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Fail startup before serving traffic when production invariants cannot be proven. */
@Component
@Profile("prod")
class ProductionSecurityGuard implements SmartInitializingSingleton {
    static final String PRIVILEGED_RUNTIME = """
            SELECT r.rolsuper OR r.rolcreaterole OR r.rolcreatedb
                OR has_table_privilege(current_user,'public.audit_logs','UPDATE,DELETE,TRUNCATE,TRIGGER')
                OR has_schema_privilege(current_user,'public','CREATE')
                OR pg_has_role(current_user,(SELECT nspowner FROM pg_namespace WHERE nspname='public'),'MEMBER')
                OR pg_has_role(current_user,(SELECT relowner FROM pg_class WHERE oid='public.audit_logs'::regclass),'MEMBER')
                OR pg_has_role(current_user,(SELECT datdba FROM pg_database WHERE datname=current_database()),'MEMBER')
            FROM pg_roles r WHERE r.rolname=current_user
            """;
    static final String MIGRATOR_MEMBERSHIP = "SELECT pg_has_role(current_user,CAST(? AS name),'MEMBER')";
    private final Environment environment;
    private final JdbcTemplate jdbc;
    ProductionSecurityGuard(Environment environment, JdbcTemplate jdbc) {
        this.environment=environment; this.jdbc=jdbc;
    }
    @Override
    public void afterSingletonsInstantiated() {
        require(Boolean.parseBoolean(value("app.auth.cookie-secure")));
        List<String> origins=Binder.get(environment).bind("app.cors.allowed-origins",Bindable.listOf(String.class)).orElse(List.of());
        require(!origins.isEmpty() && origins.stream().allMatch(this::https));
        require(https(value("app.payment.sandbox.checkout-base-url")) && https(value("app.auth.password-reset-url")));
        List<String> secrets=List.of(value("app.auth.jwt-hmac-secret"),value("app.ticketing.qr-signing-secret"),value("app.payment.sandbox.webhook-secret"));
        require(new java.util.HashSet<>(secrets).size()==3);
        for(String secret:secrets) {
            String lower=secret.toLowerCase(Locale.ROOT);
            require(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>=32
                    && List.of("local-development","test-only","change-me","replace","example","demo").stream().noneMatch(lower::contains));
        }
        require(Set.of("INFO","WARN","ERROR","OFF").contains(value("logging.level.root").toUpperCase(Locale.ROOT)));
        var levels=Binder.get(environment).bind("logging.level",Bindable.mapOf(String.class,String.class)).orElse(java.util.Map.of());
        require(levels.values().stream().allMatch(level -> Set.of("INFO","WARN","ERROR","OFF").contains(level.toUpperCase(Locale.ROOT))));
        require(!value("spring.datasource.username").isBlank()
                && !value("spring.flyway.user").isBlank()
                && !value("spring.flyway.user").equals(value("spring.datasource.username")));
        require(!Boolean.parseBoolean(environment.getProperty("app.media.cloudinary.direct-upload-enabled","false")));
        require(Boolean.FALSE.equals(jdbc.queryForObject(PRIVILEGED_RUNTIME,Boolean.class)));
        require(Boolean.FALSE.equals(jdbc.queryForObject(MIGRATOR_MEMBERSHIP,Boolean.class,value("spring.flyway.user"))));
    }
    private String value(String key) { return environment.getProperty(key,""); }
    private boolean https(String value) {
        try {
            URI uri=URI.create(value);
            return "https".equals(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null && !value.contains("*");
        } catch(IllegalArgumentException invalid) { return false; }
    }
    private void require(boolean condition) {
        if(!condition) throw new IllegalStateException("Production security configuration or runtime database privileges are unsafe");
    }
}
