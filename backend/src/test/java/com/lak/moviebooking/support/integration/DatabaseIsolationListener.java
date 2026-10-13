package com.lak.moviebooking.support.integration;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;

/** Clear shared-container fixtures before transactions and @Sql create each test's data. */
public final class DatabaseIsolationListener extends AbstractTestExecutionListener {
    @Override
    public int getOrder() { return 3500; }

    @Override
    public void beforeTestMethod(TestContext context) {
        JdbcTemplate jdbc = context.getApplicationContext().getBean(JdbcTemplate.class);
        var tables = jdbc.queryForList("""
                SELECT quote_ident(tablename) FROM pg_tables
                WHERE schemaname='public' AND tablename NOT IN ('roles','flyway_schema_history')
                ORDER BY tablename
                """, String.class);
        if (!tables.isEmpty()) jdbc.execute("TRUNCATE TABLE " + String.join(",", tables) + " CASCADE");
    }
}
