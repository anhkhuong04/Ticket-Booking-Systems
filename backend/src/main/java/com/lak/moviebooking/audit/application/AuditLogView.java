package com.lak.moviebooking.audit.application;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
public record AuditLogView(UUID id, UUID actorId, String action, String entityType, UUID entityId,
                           String scopeType, UUID cinemaId, String requestId, Instant createdAt, Map<String, String> metadata) { }
