package com.lak.moviebooking.audit.api;
import java.time.Instant;
import java.util.UUID;
import com.lak.moviebooking.audit.application.*;
import com.lak.moviebooking.common.api.pagination.PageResponse;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/audit-logs")
public class AuditController {
    private final AuditQuery audit;
    private final AuditReadAuthorization scope;
    private final AuditExport export;
    public AuditController(AuditQuery audit, AuditReadAuthorization scope, AuditExport export) { this.audit = audit; this.scope = scope; this.export=export; }
    @GetMapping public PageResponse<AuditLogView> search(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam Instant from, @RequestParam Instant to, @RequestParam(required=false) UUID cinemaId,
            @RequestParam(required=false) String action, @RequestParam(required=false) UUID actorId,
            @RequestParam(required=false) String entityType, @RequestParam(required=false) UUID entityId,
            @RequestParam(required=false) String requestId, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        if (cinemaId != null) scope.requireAccess(actor, cinemaId);
        var result = audit.search(new AuditSearchCriteria(from, to, cinemaId, action, actorId, entityType, entityId, requestId, page, size), scope.accessibleCinemaIds(actor), actor.roles().contains("SUPER_ADMIN"));
        return new PageResponse<>(result.content(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }
    @GetMapping("/export") public org.springframework.http.ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam Instant from, @RequestParam Instant to, @RequestParam(required=false) UUID cinemaId,
            @RequestParam(required=false) String action, @RequestParam(required=false) UUID actorId,
            @RequestParam(required=false) String entityType, @RequestParam(required=false) UUID entityId,
            @RequestParam(required=false) String requestId) {
        if(cinemaId!=null) scope.requireAccess(actor,cinemaId);
        var criteria=new AuditSearchCriteria(from,to,cinemaId,action,actorId,entityType,entityId,requestId,0,100);
        var artifact=export.generate(actor.userId(),criteria,scope.accessibleCinemaIds(actor),actor.roles().contains("SUPER_ADMIN"));
        return com.lak.moviebooking.common.api.CsvResponse.download(artifact,"audit-logs.csv");
    }
    @GetMapping("/{id}") public AuditLogView find(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id) {
        return audit.find(id, scope.accessibleCinemaIds(actor), actor.roles().contains("SUPER_ADMIN"));
    }
}
