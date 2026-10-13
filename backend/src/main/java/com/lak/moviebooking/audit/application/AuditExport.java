package com.lak.moviebooking.audit.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.common.csv.CsvArtifact;
import com.lak.moviebooking.common.csv.CsvEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuditExport {
    private final AuditQuery query;
    private final ExportAudit audit;
    public AuditExport(AuditQuery query, ExportAudit audit) { this.query=query; this.audit=audit; }
    public CsvArtifact generate(UUID actor, AuditSearchCriteria c, Set<UUID> scope, boolean all) {
        Map<String,String> filters=new HashMap<>(Map.of("filterFrom",c.from().toString(),"filterTo",c.to().toString()));
        put(filters,"filterAction",c.action()); put(filters,"filterActorId",c.actorId());
        put(filters,"filterEntityType",c.entityType()); put(filters,"filterEntityId",c.entityId());
        put(filters,"filterRequestId",c.requestId());
        CsvEncoder csv=new CsvEncoder("id","createdAt","actorId","action","entityType","entityId","scopeType","cinemaId","requestId");
        CsvArtifact artifact;
        try {
            long count=query.export(c,scope,all,r->csv.row(r.id(),r.createdAt(),r.actorId(),r.action(),r.entityType(),r.entityId(),r.scopeType(),r.cinemaId(),r.requestId()));
            artifact=new CsvArtifact(csv.bytes(),count);
        } catch(RuntimeException failure) { audit.record(actor,c.cinemaId(),"AUDIT_EXPORTED",filters,null); throw failure; }
        audit.record(actor,c.cinemaId(),"AUDIT_EXPORTED",filters,artifact);
        return artifact;
    }
    private void put(Map<String,String> filters,String key,Object value) { if(value!=null) filters.put(key,value.toString()); }
}
