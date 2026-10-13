package com.lak.moviebooking.audit.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AuditQueryIT extends SeatHoldManagementIT {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired AccessTokenIssuer tokens;
    @Autowired AuditLogWriter audit;
    @Autowired com.lak.moviebooking.cinema.application.CinemaAdministration cinemas;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.lak.moviebooking.showtime.application.ShowtimeManagement showtimes;
    private static final Instant FROM = Instant.parse("2026-10-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-10-31T00:00:00Z");

    @Test void scopesListAndDetailWithoutInferringHistoricalScopeFromEntity() throws Exception {
        var f = fixture(); var other = fixture(); UUID cinema = cinema(f.showtimeId());
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())", f.firstUserId(), cinema);
        UUID own = log(cinema, "CINEMA", "TEST_CHANGED", "safe-request", "{}");
        UUID cross = log(cinema(other.showtimeId()), "CINEMA", "TEST_CHANGED", null, "{}");
        UUID global = log(null, "GLOBAL", "TEST_CHANGED", null, "{}");
        UUID legacy = log(null, "UNKNOWN", "TEST_CHANGED", null, "{}");
        String manager = token(f.firstUserId(), "CINEMA_MANAGER");
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + manager).param("from", FROM.toString()).param("to", TO.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1)).andExpect(jsonPath("content[0].id").value(own.toString()));
        mvc.perform(get("/api/admin/audit-logs/{id}", own).header("Authorization", "Bearer " + manager)).andExpect(status().isOk());
        for (UUID id : new UUID[]{cross, global, legacy}) mvc.perform(get("/api/admin/audit-logs/{id}", id).header("Authorization", "Bearer " + manager)).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + manager).param("from", FROM.toString()).param("to", TO.toString()).param("cinemaId", cinema(other.showtimeId()).toString())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs/{id}", own).header("Authorization", "Bearer " + token(other.firstUserId(), "CINEMA_MANAGER"))).andExpect(status().isForbidden());
    }

    @Test void filtersStablePagesAndSanitizesLegacyMetadata() throws Exception {
        var f = fixture(); String admin = token(f.firstUserId(), "SUPER_ADMIN");
        UUID first = log(null, "UNKNOWN", "TEST_CHANGED", "request-1", "{\"password\":\"secret\",\"status\":\"user@example.com\",\"count\":\"2\"}");
        UUID second = log(null, "GLOBAL", "TEST_CHANGED", "request-1", "{}");
        mvc.perform(get("/api/admin/audit-logs/{id}", first).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("metadata.count").value("2")).andExpect(jsonPath("metadata.password").doesNotExist()).andExpect(jsonPath("metadata.status").doesNotExist());
        // PostgreSQL UUID ordering is unsigned hexadecimal; compare textual UUIDs for equal-time ties.
        String sorted = first.toString().compareTo(second.toString()) > 0 ? first.toString() : second.toString();
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + admin).param("from", FROM.toString()).param("to", TO.toString()).param("requestId", "request-1").param("action", "TEST_CHANGED").param("entityType", "test").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(2)).andExpect(jsonPath("content[0].id").value(sorted));
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + admin).param("from", FROM.toString()).param("to", "2026-11-15T00:00:00Z")).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("INVALID_AUDIT_FILTER"));
        mvc.perform(get("/api/admin/audit-logs")).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT metadata->>'password' FROM audit_logs WHERE id=?", String.class, first)).isEqualTo("secret");
    }
    @Test void snapshotsMutationScopeAndChangedStatusWithRollback() {
        var f = fixture(); UUID cinema = cinema(f.showtimeId());
        var command = new com.lak.moviebooking.cinema.application.CinemaWriteCommand("Cinema", "Address", "City", "Asia/Ho_Chi_Minh", "INACTIVE");
        cinemas.updateCinema(f.firstUserId(), cinema, command);
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE action='CINEMA_UPDATED'", String.class)).isEqualTo("CINEMA");
        assertThat(jdbc.queryForObject("SELECT cinema_id FROM audit_logs WHERE action='CINEMA_UPDATED'", UUID.class)).isEqualTo(cinema);
        assertThat(jdbc.queryForObject("SELECT metadata->>'beforeStatus' FROM audit_logs WHERE action='CINEMA_UPDATED'", String.class)).isEqualTo("ACTIVE");
        new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx -> {
            cinemas.updateCinema(f.firstUserId(), cinema, new com.lak.moviebooking.cinema.application.CinemaWriteCommand("Cinema", "Address", "City", "Asia/Ho_Chi_Minh", "ACTIVE"));
            tx.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='CINEMA_UPDATED'", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM cinemas WHERE id=?", String.class, cinema)).isEqualTo("INACTIVE");
    }
    @Test @org.junit.jupiter.api.Timeout(value=10, threadMode=org.junit.jupiter.api.Timeout.ThreadMode.SEPARATE_THREAD)
    void cancellationLocksOnlyShowtimeAndKeepsScopedIndependentRequestAfterRollback() {
        var f = fixture();
        new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx -> {
            showtimes.cancelShowtime(f.firstUserId(), f.showtimeId());
            tx.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE action='SHOWTIME_CANCELLATION_REQUESTED'", String.class)).isEqualTo("CINEMA");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='SHOWTIME_CANCELLED'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM showtimes WHERE id=?", String.class, f.showtimeId())).isEqualTo("SCHEDULED");
    }
    private String token(UUID id, String role) { jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role); return tokens.issue(id,Set.of(role),Instant.now()); }
    private UUID cinema(UUID showtime) { return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?", UUID.class, showtime); }
    private UUID log(UUID cinema, String scope, String action, String request, String metadata) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO audit_logs(id,action,entity_type,metadata,created_at,scope_type,cinema_id,request_id) VALUES(?,?,'test',CAST(? AS jsonb),?,?,?,?)", id, action, metadata, OffsetDateTime.ofInstant(FROM.plusSeconds(1), ZoneOffset.UTC), scope, cinema, request);
        return id;
    }
}
