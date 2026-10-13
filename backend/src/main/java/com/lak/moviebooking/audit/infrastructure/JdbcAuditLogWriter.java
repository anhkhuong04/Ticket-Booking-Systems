package com.lak.moviebooking.audit.infrastructure;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class JdbcAuditLogWriter implements AuditLogWriter {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ObjectMapper json;
    JdbcAuditLogWriter(JdbcTemplate jdbc, Clock clock, ObjectMapper json) {
        this.jdbc = jdbc; this.clock = clock; this.json = json;
    }
    @Override
    public void record(UUID actor, String action, String entityType, UUID entityId, Map<String, String> metadata) {
        record(new AuditRecord(actor, action, entityType, entityId, AuditRecord.Scope.UNKNOWN, null, null, metadata));
    }
    @Override
    public void record(AuditRecord record) {
        String requestId = record.requestId();
        if (requestId == null) {
            String candidate = MDC.get("request_id");
            if (candidate != null && candidate.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) requestId = candidate;
        }
        jdbc.update("""
                INSERT INTO audit_logs(id,actor_id,action,entity_type,entity_id,metadata,created_at,scope_type,cinema_id,request_id)
                VALUES(?,?,?,?,?,CAST(? AS jsonb),?,?,?,?)
                """, UUID.randomUUID(), record.actorId(), record.action(), record.entityType(), record.entityId(),
                json.writeValueAsString(record.metadata()), clock.instant().atOffset(ZoneOffset.UTC),
                record.scopeType().name(), record.cinemaId(), requestId);
    }
}
