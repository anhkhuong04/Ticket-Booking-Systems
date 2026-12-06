package com.lak.moviebooking.refund.infrastructure;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import javax.sql.DataSource;

import com.lak.moviebooking.common.observability.OperationalGaugeSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class RefundGaugeSource implements OperationalGaugeSource {

    private final JdbcTemplate jdbc;

    RefundGaugeSource(DataSource dataSource) {
        this.jdbc = OperationalGaugeSource.boundedJdbc(dataSource);
    }

    @Override
    public String name() {
        return "refund";
    }

    @Override
    public Map<String, Long> sample(Instant now) {
        return OperationalGaugeSource.read(jdbc, """
                SELECT count(*) FILTER (WHERE status = 'REQUESTED' AND attempt_count > 0) AS "lak.refund.retrying",
                       count(*) FILTER (WHERE status = 'REQUESTED' AND next_attempt_at <= ?) AS "lak.refund.overdue",
                       count(*) FILTER (WHERE status = 'REFUND_FAILED') AS "lak.refund.failed"
                FROM refunds WHERE status IN ('REQUESTED', 'REFUND_FAILED')
                """, now.minusSeconds(120).atOffset(ZoneOffset.UTC));
    }
}
