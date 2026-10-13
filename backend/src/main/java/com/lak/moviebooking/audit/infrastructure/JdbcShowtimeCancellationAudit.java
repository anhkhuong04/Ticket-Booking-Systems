package com.lak.moviebooking.audit.infrastructure;

import java.util.Map;
import java.util.UUID;

import com.lak.moviebooking.audit.application.ShowtimeCancellationAudit;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JdbcShowtimeCancellationAudit implements ShowtimeCancellationAudit {
    private final AuditLogWriter writer;

    JdbcShowtimeCancellationAudit(AuditLogWriter writer) {
        this.writer = writer;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequested(UUID actorId, UUID showtimeId) {
        writer.record(actorId, "SHOWTIME_CANCELLATION_REQUESTED", "showtime", showtimeId, Map.of());
    }
}
