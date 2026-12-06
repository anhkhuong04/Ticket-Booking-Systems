package com.lak.moviebooking.reservation.infrastructure;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import javax.sql.DataSource;

import com.lak.moviebooking.common.observability.OperationalGaugeSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class SeatHoldGaugeSource implements OperationalGaugeSource {

    private final JdbcTemplate jdbc;

    SeatHoldGaugeSource(DataSource dataSource) {
        this.jdbc = OperationalGaugeSource.boundedJdbc(dataSource);
    }

    @Override
    public String name() {
        return "hold";
    }

    @Override
    public Map<String, Long> sample(Instant now) {
        return OperationalGaugeSource.read(jdbc, """
                SELECT count(*) FILTER (WHERE expires_at > ?) AS "lak.hold.active",
                       count(*) FILTER (WHERE expires_at <= ?) AS "lak.hold.overdue"
                FROM seat_holds WHERE status = 'ACTIVE'
                """, now.atOffset(ZoneOffset.UTC), now.atOffset(ZoneOffset.UTC));
    }
}
