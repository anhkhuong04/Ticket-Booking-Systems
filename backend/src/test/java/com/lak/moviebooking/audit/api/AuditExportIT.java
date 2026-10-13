package com.lak.moviebooking.audit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import com.lak.moviebooking.audit.application.*;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfigureMockMvc
class AuditExportIT extends SeatHoldManagementIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired AccessTokenIssuer tokens;
    @Autowired PlatformTransactionManager transactions;
    @MockitoSpyBean AuditQuery query;
    private static final String FROM="2026-10-01T00:00:00Z", TO="2026-10-31T00:00:00Z";
    private MockHttpServletRequestBuilder export(String token) {
        return get("/api/admin/audit-logs/export").header("Authorization","Bearer "+token).accept("text/csv","application/json").header("X-Request-Id","csv-audit-test")
                .param("from",FROM).param("to",TO).param("action","TEST_CHANGED");
    }
    private String token(UUID id,String role) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
    private UUID cinema(UUID show) { return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?",UUID.class,show); }
    private UUID log(UUID actor,UUID cinema,String scope,String request,String metadata) {
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO audit_logs(id,actor_id,action,entity_type,entity_id,metadata,created_at,scope_type,cinema_id,request_id) VALUES(?,?,'TEST_CHANGED','showtime',?,CAST(? AS jsonb),?,?,?,?)",id,actor,id,metadata,OffsetDateTime.parse(FROM).plusSeconds(1),scope,cinema,request);
        return id;
    }
    @Test void exportsFullFilterOnlyAuthorizedAllowlistedColumnsAndRecordsGeneration() throws Exception {
        var f=fixture();var other=fixture();UUID cinema=cinema(f.showtimeId());
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",f.firstUserId(),cinema);
        UUID own=log(f.firstUserId(),cinema,"CINEMA","source-1","{\"email\":\"private@example.com\",\"phone\":\"0123456789\",\"signature\":\"raw-signature\",\"qr\":\"raw-qr\",\"status\":\"ACTIVE\"}");
        UUID second=log(f.firstUserId(),cinema,"CINEMA","source-1","{}");
        UUID cross=log(other.firstUserId(),cinema(other.showtimeId()),"CINEMA","source-1","{}");
        UUID global=log(f.firstUserId(),null,"GLOBAL","source-1","{}");UUID unknown=log(f.firstUserId(),null,"UNKNOWN","source-1","{}");
        String manager=token(f.firstUserId(),"CINEMA_MANAGER");
        var response=mvc.perform(export(manager).param("actorId",f.firstUserId().toString()).param("entityType","showtime").param("requestId","source-1").param("page","1").param("size","1"))
                .andExpect(status().isOk()).andExpect(content().contentType("text/csv;charset=UTF-8")).andExpect(header().string("Content-Disposition","attachment; filename=\"audit-logs.csv\""))
                .andReturn().getResponse();
        assertThat(response.getContentAsByteArray()).startsWith((byte)0xef,(byte)0xbb,(byte)0xbf);
        String csv=new String(response.getContentAsByteArray(),StandardCharsets.UTF_8);
        assertThat(csv).contains(own.toString(),second.toString()).doesNotContain(cross.toString(),global.toString(),unknown.toString(),"metadata","private@example.com","0123456789","raw-qr","raw-signature","ACTIVE");
        assertThat(jdbc.queryForObject("SELECT metadata->>'count' FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo("2");
        assertThat(jdbc.queryForObject("SELECT metadata->>'filterActorId' FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo(f.firstUserId().toString());
        assertThat(jdbc.queryForObject("SELECT metadata->>'status' FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo("GENERATED");
        assertThat(jdbc.queryForObject("SELECT request_id FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo("csv-audit-test");
        assertThat(jdbc.queryForObject("SELECT actor_id FROM audit_logs WHERE action='AUDIT_EXPORTED'",UUID.class)).isEqualTo(f.firstUserId());
        mvc.perform(export(manager).param("cinemaId",cinema(other.showtimeId()).toString())).andExpect(status().isForbidden()).andExpect(header().doesNotExist("Content-Disposition"));
        mvc.perform(export(token(other.firstUserId(),"CINEMA_MANAGER"))).andExpect(status().isForbidden());
        String sa=token(other.secondUserId(),"SUPER_ADMIN");
        String all=new String(mvc.perform(export(sa)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
        assertThat(all).contains(global.toString(),unknown.toString(),cross.toString());
        mvc.perform(get("/api/admin/audit-logs/export").header("Authorization","Bearer "+manager).param("from",FROM).param("to","2026-12-01T00:00:00Z")).andExpect(status().isUnprocessableEntity());
    }
    @Test void allowsExactlyTenThousandAndFailsBeforeDownloadWhenCountExceedsLimit() throws Exception {
        var f=fixture();String sa=token(f.firstUserId(),"SUPER_ADMIN");
        jdbc.update("INSERT INTO audit_logs(id,action,entity_type,metadata,created_at,scope_type) SELECT gen_random_uuid(),'TEST_CHANGED','test','{}',?::timestamptz,'GLOBAL' FROM generate_series(1,10000)",FROM);
        mvc.perform(export(sa)).andExpect(status().isOk());
        log(f.firstUserId(),null,"GLOBAL",null,"{}");
        mvc.perform(export(sa)).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("EXPORT_LIMIT_EXCEEDED")).andExpect(header().doesNotExist("Content-Disposition"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='AUDIT_EXPORTED' AND metadata->>'status'='GENERATED'",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='AUDIT_EXPORTED' AND metadata->>'status'='FAILED'",Long.class)).isEqualTo(1);
    }
    @Test void keysetBatchesAndCountUseOneRepeatableReadSnapshot() throws Exception {
        var f=fixture();String sa=token(f.firstUserId(),"SUPER_ADMIN");
        jdbc.update("INSERT INTO audit_logs(id,action,entity_type,metadata,created_at,scope_type) SELECT gen_random_uuid(),'TEST_CHANGED','test','{}',?::timestamptz,'GLOBAL' FROM generate_series(1,600)",FROM);
        var worker=Executors.newSingleThreadExecutor();var once=new AtomicBoolean();UUID[] added={null};
        try {
            doAnswer(invocation->{
                Consumer<AuditLogView> original=invocation.getArgument(3);
                invocation.getArguments()[3]=(Consumer<AuditLogView>) row->{
                    if(once.compareAndSet(false,true)) {
                        try { added[0]=worker.submit(()->new TransactionTemplate(transactions).execute(tx->log(f.firstUserId(),null,"GLOBAL","late-row","{}"))).get(5,TimeUnit.SECONDS); }
                        catch(Exception e) { throw new IllegalStateException(e); }
                    }
                    original.accept(row);
                };
                return invocation.callRealMethod();
            }).when(query).export(any(),anySet(),anyBoolean(),any());
            String first=new String(mvc.perform(export(sa)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
            assertThat(first).doesNotContain(added[0].toString());
            assertThat(jdbc.queryForObject("SELECT metadata->>'count' FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo("600");
            String second=new String(mvc.perform(export(sa)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
            assertThat(second).contains(added[0].toString());
        } finally { worker.shutdownNow(); }
    }
    @Test void timeoutIsJsonAndCannotCreateACompletedExportEvent() throws Exception {
        var f=fixture();String sa=token(f.firstUserId(),"SUPER_ADMIN");
        doThrow(new TransactionTimedOutException("internal details")).when(query).export(any(),anySet(),anyBoolean(),any());
        mvc.perform(export(sa)).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("code").value("EXPORT_TIMED_OUT")).andExpect(header().doesNotExist("Content-Disposition"));
        assertThat(jdbc.queryForObject("SELECT metadata->>'status' FROM audit_logs WHERE action='AUDIT_EXPORTED'",String.class)).isEqualTo("FAILED");
    }
}
