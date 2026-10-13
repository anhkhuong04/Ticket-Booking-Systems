package com.lak.moviebooking.payment.infrastructure;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.payment.application.PaymentReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcPaymentReportingQuery implements PaymentReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcPaymentReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    @Override public List<PaidFact> paid(Set<UUID> ids, Instant from, Instant to) {
        if(ids.isEmpty()) return List.of();
        if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");
        return jdbc.query("SELECT booking_id,(paid_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS day,amount FROM payments WHERE status='SUCCESS' AND booking_id IN (:ids) AND paid_at>=:from AND paid_at<:to",new MapSqlParameterSource("ids",ids).addValue("from",from.atOffset(ZoneOffset.UTC)).addValue("to",to.atOffset(ZoneOffset.UTC)),(r,n)->new PaidFact(r.getObject("booking_id",UUID.class),r.getObject("day",LocalDate.class),r.getLong("amount")));
    }
}
