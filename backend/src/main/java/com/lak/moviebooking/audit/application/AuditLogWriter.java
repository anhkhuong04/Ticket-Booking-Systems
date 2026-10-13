package com.lak.moviebooking.audit.application;

import java.util.Map;
import java.util.UUID;

/** Cross-module contract for append-only records of sensitive state changes. */
public interface AuditLogWriter {

    void record(UUID actorId, String action, String entityType, UUID entityId, Map<String, String> metadata);

    default void recordGlobal(UUID actor, String action, String type, UUID id, Map<String, String> metadata) {
        recordScoped(actor, action, type, id, null, metadata);
    }

    default void recordScoped(UUID actor, String action, String type, UUID id, UUID cinema, Map<String, String> metadata) {
        record(new AuditRecord(actor, action, type, id, cinema == null ? AuditRecord.Scope.GLOBAL : AuditRecord.Scope.CINEMA, cinema, null, metadata));
    }

    default void record(AuditRecord record) {
        record(record.actorId(), record.action(), record.entityType(), record.entityId(), record.metadata());
    }
}
