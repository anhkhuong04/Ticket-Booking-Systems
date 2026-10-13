package com.lak.moviebooking.audit.application;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
/** Output port implemented by authorization; audit must not depend back on its writer's callers. */
public interface AuditReadAuthorization {
    void requireAccess(AuthenticatedPrincipal actor, UUID cinemaId);
    Set<UUID> accessibleCinemaIds(AuthenticatedPrincipal actor);
}
