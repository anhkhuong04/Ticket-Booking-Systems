package com.lak.moviebooking.audit.infrastructure;

import java.util.Map;
import java.util.UUID;

import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.DeniedAccessAudit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JdbcDeniedAccessAudit implements DeniedAccessAudit {

    private final AuditLogWriter writer;

    JdbcDeniedAccessAudit(AuditLogWriter writer) {
        this.writer = writer;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID actorId, String path, String requiredAuthority) {
        writer.record(actorId, "AUTHORIZATION_DENIED", "http_request", null,
                Map.of("path", path, "requiredAuthority", requiredAuthority));
    }
}
