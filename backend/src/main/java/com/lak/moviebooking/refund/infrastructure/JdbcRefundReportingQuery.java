package com.lak.moviebooking.refund.infrastructure;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.refund.application.RefundReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcRefundReportingQuery implements RefundReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcRefundReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    private void validate(Set<UUID> ids) { if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large"); }
    @Override public List<RefundFact> refunded(Set<UUID> ids, Instant from, Instant to) {
        if(ids.isEmpty()) return List.of(); validate(ids);
        return jdbc.query("SELECT booking_id,(refunded_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS day,sum(amount) AS amount FROM refunds WHERE status='REFUNDED' AND booking_id IN (:ids) AND refunded_at>=:from AND refunded_at<:to GROUP BY booking_id,day",new MapSqlParameterSource("ids",ids).addValue("from",from.atOffset(ZoneOffset.UTC)).addValue("to",to.atOffset(ZoneOffset.UTC)),(r,n)->new RefundFact(r.getObject("booking_id",UUID.class),r.getObject("day",LocalDate.class),r.getLong("amount")));
    }
    @Override public Map<UUID, Flags> flags(Set<UUID> ids, Instant overdueBefore) {
        if(ids.isEmpty()) return Map.of(); validate(ids); Map<UUID, Flags> result=new HashMap<>();
        jdbc.query("SELECT booking_id,bool_or(status='REQUESTED' AND requested_at<:before) AS overdue,bool_or(status='REFUND_FAILED') AS failed FROM refunds WHERE booking_id IN (:ids) GROUP BY booking_id",new MapSqlParameterSource("ids",ids).addValue("before",overdueBefore.atOffset(ZoneOffset.UTC)),(r)-> { result.put(r.getObject("booking_id",UUID.class),new Flags(r.getBoolean("overdue"),r.getBoolean("failed"))); });
        return Map.copyOf(result);
    }
}
