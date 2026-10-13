package com.lak.moviebooking.audit.application;
import java.util.Set;
import java.util.UUID;
public interface AuditQuery {
    AuditSearchResult search(AuditSearchCriteria criteria, Set<UUID> authorizedCinemas, boolean allCinemas);
    long export(AuditSearchCriteria criteria, Set<UUID> authorizedCinemas, boolean allCinemas, java.util.function.Consumer<AuditLogView> rows);
    AuditLogView find(UUID id, Set<UUID> authorizedCinemas, boolean allCinemas);
}
