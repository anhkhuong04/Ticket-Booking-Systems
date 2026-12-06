package com.lak.moviebooking.payment.infrastructure;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import javax.sql.DataSource;

import com.lak.moviebooking.common.observability.OperationalGaugeSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class PaymentGaugeSource implements OperationalGaugeSource {

    private final JdbcTemplate jdbc;

    PaymentGaugeSource(DataSource dataSource) {
        this.jdbc = OperationalGaugeSource.boundedJdbc(dataSource);
    }

    @Override
    public String name() {
        return "payment";
    }

    @Override
    public Map<String, Long> sample(Instant now) {
        return OperationalGaugeSource.read(jdbc, """
                SELECT count(*) AS "lak.payment.awaiting.callback"
                FROM payments
                WHERE status = 'INITIATED' AND (created_at <= ? OR expires_at <= ?)
                """, now.minusSeconds(120).atOffset(ZoneOffset.UTC), now.atOffset(ZoneOffset.UTC));
    }
}
