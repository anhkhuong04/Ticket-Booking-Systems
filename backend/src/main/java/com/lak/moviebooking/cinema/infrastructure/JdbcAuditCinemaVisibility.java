package com.lak.moviebooking.cinema.infrastructure;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditCinemaVisibility;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
@Component
class JdbcAuditCinemaVisibility implements AuditCinemaVisibility {
    private final JdbcTemplate jdbc;
    JdbcAuditCinemaVisibility(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override public boolean exists(UUID id) { return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM cinemas WHERE id=?)", Boolean.class, id)); }
}
