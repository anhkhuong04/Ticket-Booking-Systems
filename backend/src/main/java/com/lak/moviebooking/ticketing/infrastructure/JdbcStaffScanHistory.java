package com.lak.moviebooking.ticketing.infrastructure;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.ticketing.application.StaffScanHistory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcStaffScanHistory implements StaffScanHistory {

    private final NamedParameterJdbcTemplate jdbc;

    JdbcStaffScanHistory(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page search(Set<UUID> cinemaIds, Instant from, Instant until, int page, int size) {
        // The authorizer returns an empty set only for SUPER_ADMIN and rejects unassigned staff.
        String where = " WHERE scan.scanned_at >= :from AND scan.scanned_at < :until"
                + (cinemaIds.isEmpty() ? "" : " AND scan.cinema_id IN (:cinemaIds)");
        var params = new MapSqlParameterSource()
                .addValue("from", from.atOffset(ZoneOffset.UTC))
                .addValue("until", until.atOffset(ZoneOffset.UTC))
                .addValue("cinemaIds", cinemaIds)
                .addValue("limit", size)
                .addValue("offset", (long) page * size);
        long total = jdbc.queryForObject("SELECT count(*) FROM ticket_scan_logs scan" + where, params, Long.class);
        var content = jdbc.query("""
                SELECT ticket.ticket_code, scan.scanned_at, scanner.full_name, cinema.name, scan.result
                FROM ticket_scan_logs scan
                JOIN tickets ticket ON ticket.id = scan.ticket_id
                JOIN users scanner ON scanner.id = scan.scanner_user_id
                JOIN cinemas cinema ON cinema.id = scan.cinema_id
                """ + where + " ORDER BY scan.scanned_at DESC, scan.id DESC LIMIT :limit OFFSET :offset",
                params, (row, index) -> new Entry(row.getString("ticket_code"),
                        row.getObject("scanned_at", OffsetDateTime.class).toInstant(),
                        row.getString("full_name"), row.getString("name"), row.getString("result")));
        return new Page(content, total);
    }
}
