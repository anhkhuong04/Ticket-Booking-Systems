package com.lak.moviebooking.audit.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.audit.application.*;
import com.lak.moviebooking.common.application.error.ApplicationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
class JdbcAuditQuery implements AuditQuery {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;
    JdbcAuditQuery(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc = new NamedParameterJdbcTemplate(jdbc); this.json = json; }
    @Override @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AuditSearchResult search(AuditSearchCriteria c, Set<UUID> cinemas, boolean all) {
        Map<String,Object> args=new HashMap<>();
        StringBuilder where=predicate(c,cinemas,all,args);
        long count = jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE " + where, args, Long.class);
        args.put("size", c.size()); args.put("offset", (long)c.page() * c.size());
        var content = jdbc.query("SELECT * FROM audit_logs WHERE " + where + " ORDER BY created_at DESC,id DESC LIMIT :size OFFSET :offset", args, this::map);
        return new AuditSearchResult(content, c.page(), c.size(), count, (int)((count + c.size() - 1) / c.size()));
    }
    private StringBuilder predicate(AuditSearchCriteria c, Set<UUID> cinemas, boolean all, Map<String,Object> args) {
        StringBuilder where = new StringBuilder(scope(cinemas, all, args));
        where.append(" AND created_at>=:from AND created_at<:to");
        args.put("from", c.from().atOffset(ZoneOffset.UTC)); args.put("to", c.to().atOffset(ZoneOffset.UTC));
        filter(where, args, "cinema_id", c.cinemaId()); filter(where, args, "action", c.action());
        filter(where, args, "actor_id", c.actorId()); filter(where, args, "entity_type", c.entityType());
        filter(where, args, "entity_id", c.entityId()); filter(where, args, "request_id", c.requestId());
        return where;
    }
    @Override
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ, timeoutString="${app.export.timeout-seconds:30}")
    public long export(AuditSearchCriteria c, Set<UUID> cinemas, boolean all, java.util.function.Consumer<AuditLogView> rows) {
        Map<String,Object> args=new HashMap<>();
        StringBuilder where=predicate(c,cinemas,all,args);
        long count=jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE "+where,args,Long.class);
        if(count>10_000) throw ApplicationException.businessRule("EXPORT_LIMIT_EXCEEDED","Export is limited to 10000 rows");
        args.put("size",500);
        String cursor="";
        long written=0;
        while(written<count) {
            var batch=jdbc.query("SELECT id,actor_id,action,entity_type,entity_id,scope_type,cinema_id,request_id,created_at FROM audit_logs WHERE "+where+cursor+" ORDER BY created_at DESC,id DESC LIMIT :size",args,(rs,row)->mapFields(rs,Map.of()));
            for(var row:batch) rows.accept(row);
            written+=batch.size();
            if(batch.isEmpty()) throw new IllegalStateException("Audit snapshot changed");
            var last=batch.getLast();
            args.put("afterTime",last.createdAt().atOffset(ZoneOffset.UTC)); args.put("afterId",last.id());
            cursor=" AND (created_at,id)<(:afterTime,:afterId)";
        }
        return count;
    }
    @Override @Transactional(readOnly = true)
    public AuditLogView find(UUID id, Set<UUID> cinemas, boolean all) {
        Map<String, Object> args = new HashMap<>(); String predicate = scope(cinemas, all, args); args.put("id", id);
        return jdbc.query("SELECT * FROM audit_logs WHERE id=:id AND " + predicate, args, this::map).stream().findFirst()
                .orElseThrow(() -> ApplicationException.notFound("AUDIT_LOG_NOT_FOUND", "Audit event was not found"));
    }
    private String scope(Set<UUID> cinemas, boolean all, Map<String, Object> args) {
        if (all) return "TRUE";
        if (cinemas == null || cinemas.isEmpty()) throw ApplicationException.forbidden("CINEMA_SCOPE_DENIED", "No authorized cinemas");
        args.put("cinemas", cinemas); return "scope_type='CINEMA' AND cinema_id IN (:cinemas)";
    }
    private void filter(StringBuilder where, Map<String, Object> args, String field, Object value) {
        if (value != null) { where.append(" AND ").append(field).append("=:").append(field); args.put(field, value); }
    }
    private AuditLogView map(ResultSet rs, int row) throws SQLException {
        String raw = rs.getString("metadata");
        Map<String, Object> metadata = raw.stripLeading().startsWith("{") ? json.readValue(raw, new TypeReference<Map<String, Object>>() { }) : Map.of();
        return mapFields(rs,AuditMetadata.safe(metadata));
    }
    private AuditLogView mapFields(ResultSet rs, Map<String,String> metadata) throws SQLException {
        String action = rs.getString("action"), type = rs.getString("entity_type"), request = rs.getString("request_id");
        if (!action.matches("[A-Z][A-Z0-9_]{0,119}")) action = "LEGACY_EVENT";
        if (!type.matches("[a-z][a-z0-9_]{0,119}")) type = "unknown";
        if (request != null && !request.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) request = null;
        return new AuditLogView(rs.getObject("id", UUID.class), rs.getObject("actor_id", UUID.class), action, type, rs.getObject("entity_id", UUID.class), rs.getString("scope_type"), rs.getObject("cinema_id", UUID.class), request, rs.getObject("created_at", OffsetDateTime.class).toInstant(), metadata);
    }
}
