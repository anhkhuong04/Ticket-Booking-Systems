package com.lak.moviebooking.audit.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;

import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import com.lak.moviebooking.audit.application.DeniedAccessAudit;
import com.lak.moviebooking.audit.application.ShowtimeCancellationAudit;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.flywaydb.core.Flyway;

class AuditLogWriterIT extends AbstractIntegrationTest {
    @Autowired private AuditLogWriter audit;
    @Autowired private DeniedAccessAudit denied;
    @Autowired private ShowtimeCancellationAudit cancellation;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    @org.junit.jupiter.api.Timeout(value=10, threadMode=org.junit.jupiter.api.Timeout.ThreadMode.SEPARATE_THREAD)
    void independentRequestDoesNotWaitOnAnUncommittedCinema() {
        UUID cinema = UUID.randomUUID(), entity = UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            jdbc.update("INSERT INTO cinemas(id,name,address,city,timezone,status,created_at,updated_at) VALUES(?,?,?,?,?,'ACTIVE',now(),now())", cinema,"New cinema","Address","City","Asia/Ho_Chi_Minh");
            cancellation.recordRequested(null, entity, cinema);
            tx.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE entity_id=?", String.class, entity)).isEqualTo("UNKNOWN");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinemas WHERE id=?", Long.class, cinema)).isZero();
    }

    @Test
    void persistsCinemaScopeAndRejectsUnprovableScope() {
        UUID cinema = UUID.randomUUID(), entity = UUID.randomUUID();
        jdbc.update("INSERT INTO cinemas(id,name,address,city,timezone,status,created_at,updated_at) VALUES(?,?,?,?,?,'ACTIVE',now(),now())",
                cinema, "Audit cinema", "Address", "HCMC", "Asia/Ho_Chi_Minh");
        audit.record(new AuditRecord(null, "TEST_RECORDED", "test", entity, AuditRecord.Scope.CINEMA,
                cinema, "safe-request", Map.of()));
        assertThat(jdbc.queryForObject("SELECT cinema_id FROM audit_logs WHERE entity_id=?", UUID.class, entity)).isEqualTo(cinema);
        assertThatThrownBy(() -> new AuditRecord(null, "TEST_RECORDED", "test", entity,
                AuditRecord.Scope.CINEMA, null, null, Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void upgradesLegacyLogsWithoutChangingTheirEvidence() {
        String schema = "audit_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema)
                    .target("23").load().migrate();
            UUID id = UUID.randomUUID();
            jdbc.update("INSERT INTO " + schema + ".audit_logs(id,action,entity_type,metadata,created_at) VALUES(?,'LEGACY_EVENT','test','{}',now())", id);
            Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema)
                    .target("24").load().migrate();
            assertThat(jdbc.queryForObject("SELECT scope_type FROM " + schema + ".audit_logs WHERE id=?", String.class, id)).isEqualTo("UNKNOWN");
            assertThat(jdbc.queryForObject("SELECT action FROM " + schema + ".audit_logs WHERE id=?", String.class, id)).isEqualTo("LEGACY_EVENT");
            assertThatThrownBy(() -> jdbc.update("DELETE FROM " + schema + ".audit_logs WHERE id=?", id)).isInstanceOf(DataAccessException.class);
        } finally { jdbc.execute("DROP SCHEMA " + schema + " CASCADE"); }
    }

    @Test
    void preventsChangingAndDeletingRecordedEvidence() {
        UUID entity = UUID.randomUUID();
        audit.record(null, "TEST_RECORDED", "test", entity, Map.of());
        assertThatThrownBy(() -> jdbc.update("UPDATE audit_logs SET action='CHANGED' WHERE entity_id=?", entity))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_logs WHERE entity_id=?", entity))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT action FROM audit_logs WHERE entity_id=?", String.class, entity))
                .isEqualTo("TEST_RECORDED");
    }

    @Test
    void capturesSafeRequestIdAndPreservesJsonCharacters() {
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_name='audit_logs'", String.class))
                .contains("scope_type", "cinema_id", "request_id");
        UUID entity = UUID.randomUUID();
        try (var ignored = MDC.putCloseable("request_id", "request-123")) {
            audit.record(null, "TEST_RECORDED", "test", entity, Map.of("status", "a\n\"b\"\\c"));
        }
        assertThat(jdbc.queryForObject("SELECT request_id FROM audit_logs WHERE entity_id=?", String.class, entity))
                .isEqualTo("request-123");
        assertThat(jdbc.queryForObject("SELECT metadata->>'status' FROM audit_logs WHERE entity_id=?", String.class, entity))
                .isEqualTo("a\n\"b\"\\c");
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE entity_id=?", String.class, entity))
                .isEqualTo("UNKNOWN");
    }

    @Test
    void refusesMetadataOutsideTheSafeAllowlist() {
        assertThatThrownBy(() -> audit.record(null, "TEST_RECORDED", "test", null, Map.of("password", "sensitive")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs", Long.class)).isZero();
    }

    @Test
    void rollsBackMutationEvidenceButKeepsIndependentRequestedAndDeniedEvents() {
        UUID actor = UUID.randomUUID(), entity = UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            audit.record(actor, "TEST_RECORDED", "test", entity, Map.of());
            cancellation.recordRequested(actor, entity);
            denied.record(actor, "/api/admin", "SUPER_ADMIN");
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForList("SELECT action FROM audit_logs ORDER BY action", String.class))
                .containsExactly("AUTHORIZATION_DENIED", "SHOWTIME_CANCELLATION_REQUESTED");
    }
}
