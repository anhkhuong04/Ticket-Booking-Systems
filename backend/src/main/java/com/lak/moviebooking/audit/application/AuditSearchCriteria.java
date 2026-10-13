package com.lak.moviebooking.audit.application;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
public record AuditSearchCriteria(Instant from, Instant to, UUID cinemaId, String action, UUID actorId,
                                  String entityType, UUID entityId, String requestId, int page, int size) {
    public AuditSearchCriteria {
        if (from == null || to == null || !to.isAfter(from) || Duration.between(from, to).compareTo(Duration.ofDays(31)) > 0
                || page < 0 || size < 1 || size > 100
                || action != null && !action.matches("[A-Z][A-Z0-9_]{0,119}")
                || entityType != null && !entityType.matches("[a-z][a-z0-9_]{0,119}")
                || requestId != null && !requestId.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}"))
            throw com.lak.moviebooking.common.application.error.ApplicationException.businessRule("INVALID_AUDIT_FILTER", "Audit filters must cover a valid period of at most 31 days");
    }
}
