package com.lak.moviebooking.audit.application;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.lak.moviebooking.common.csv.CsvArtifact;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Called after the read snapshot ends; success means artifact generated on the server. */
@Service
public class ExportAudit {
    private final AuditLogWriter writer;
    public ExportAudit(AuditLogWriter writer) { this.writer = writer; }
    @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 5)
    public void record(UUID actor, UUID cinema, String action, Map<String, String> filters, CsvArtifact artifact) {
        Map<String, String> metadata = new HashMap<>(filters);
        metadata.put("status", artifact == null ? "FAILED" : "GENERATED");
        if (artifact != null) {
            metadata.put("count", Long.toString(artifact.count()));
            metadata.put("sizeBytes", Integer.toString(artifact.content().length));
        }
        writer.record(new AuditRecord(actor, action, "export", null,
                cinema == null ? AuditRecord.Scope.GLOBAL : AuditRecord.Scope.CINEMA, cinema, null, metadata));
    }
}
