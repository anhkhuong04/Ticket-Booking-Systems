package com.lak.moviebooking.audit.application;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record AuditRecord(UUID actorId, String action, String entityType, UUID entityId,
                          Scope scopeType, UUID cinemaId, String requestId, Map<String, String> metadata) {
    public enum Scope { GLOBAL, CINEMA, UNKNOWN }
    private static final Set<String> SAFE_FIELDS = Set.of(
            "filterFrom", "filterTo", "filterActorId", "filterEntityId", "filterRequestId", "filterAction", "filterEntityType", "movieId", "voucherId", "report", "groupBy", "sortDirection",
            "status", "beforeStatus", "afterStatus", "cinemaId", "seatCount", "scope", "profileId",
            "workflow", "bookingId", "bookingCode", "count", "contentType", "sizeBytes", "path", "requiredAuthority",
            "version", "discountType", "discountValue", "discountAmount", "minOrderAmount", "maxDiscountAmount",
            "usageLimit", "perUserLimit", "startsAt", "endsAt", "movieIds", "cinemaIds", "restorationReason",
            "beforeDiscountType", "afterDiscountType", "beforeDiscountValue", "afterDiscountValue",
            "beforeMinOrderAmount", "afterMinOrderAmount", "beforeMaxDiscountAmount", "afterMaxDiscountAmount",
            "beforeUsageLimit", "afterUsageLimit", "beforePerUserLimit", "afterPerUserLimit",
            "beforeStartsAt", "afterStartsAt", "beforeEndsAt", "afterEndsAt",
            "beforeMovieIds", "afterMovieIds", "beforeCinemaIds", "afterCinemaIds");
    public static boolean isSafeField(String field) { return SAFE_FIELDS.contains(field); }
    public static Map<String, String> statusChanges(String before, String after) {
        return java.util.Objects.equals(before, after) ? Map.of() : Map.of("beforeStatus", before, "afterStatus", after);
    }
    public AuditRecord {
        if (action == null || !action.matches("[A-Z][A-Z0-9_]{0,119}")
                || entityType == null || !entityType.matches("[a-z][a-z0-9_]{0,119}")
                || scopeType == null || (scopeType == Scope.CINEMA) != (cinemaId != null)
                || (requestId != null && !requestId.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}"))
                || metadata == null || metadata.entrySet().stream().anyMatch(entry ->
                    !SAFE_FIELDS.contains(entry.getKey()) || entry.getValue() == null || entry.getValue().length() > 2048)) {
            throw new IllegalArgumentException("Invalid audit context or metadata");
        }
        metadata = Map.copyOf(metadata);
    }
}
