package com.lak.moviebooking.ticketing.infrastructure;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.ticketing.application.TicketReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
@Component
class JdbcTicketReportingQuery implements TicketReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcTicketReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    @Override public Set<UUID> issuedFor(Set<UUID> ids) {
        if(ids.isEmpty()) return Set.of(); if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");
        return Set.copyOf(jdbc.queryForList("SELECT DISTINCT booking_id FROM tickets WHERE booking_id IN (:ids)",java.util.Map.of("ids",ids),UUID.class));
    }
}
