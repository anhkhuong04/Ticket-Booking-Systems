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
    private final com.lak.moviebooking.audit.application.AuditCinemaVisibility cinemas;

    JdbcShowtimeCancellationAudit(AuditLogWriter writer, com.lak.moviebooking.audit.application.AuditCinemaVisibility cinemas) {
        this.writer = writer;
        this.cinemas = cinemas;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequested(UUID actorId, UUID showtimeId) {
        writer.record(actorId, "SHOWTIME_CANCELLATION_REQUESTED", "showtime", showtimeId, Map.of());
    }
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequested(UUID actorId, UUID showtimeId, UUID cinemaId) {
        // A separate transaction must not wait on a cinema inserted by the suspended caller.
        boolean visible = cinemaId != null && cinemas.exists(cinemaId);
        if (visible) writer.recordScoped(actorId, "SHOWTIME_CANCELLATION_REQUESTED", "showtime", showtimeId, cinemaId, Map.of());
        else writer.record(actorId, "SHOWTIME_CANCELLATION_REQUESTED", "showtime", showtimeId, Map.of());
    }
}
