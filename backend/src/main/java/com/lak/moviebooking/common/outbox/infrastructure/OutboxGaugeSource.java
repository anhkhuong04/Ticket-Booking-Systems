package com.lak.moviebooking.common.outbox.infrastructure;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import javax.sql.DataSource;

import com.lak.moviebooking.common.observability.OperationalGaugeSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class OutboxGaugeSource implements OperationalGaugeSource {

    private final JdbcTemplate jdbc;

    OutboxGaugeSource(DataSource dataSource) {
        this.jdbc = OperationalGaugeSource.boundedJdbc(dataSource);
    }

    @Override
    public String name() {
        return "outbox";
    }

    @Override
    public Map<String, Long> sample(Instant now) {
        return OperationalGaugeSource.read(jdbc, """
                SELECT count(*) FILTER (WHERE status <> 'DEAD_LETTER') AS "lak.outbox.pending",
                       count(*) FILTER (WHERE status = 'DEAD_LETTER') AS "lak.outbox.dead.letter",
                       count(*) FILTER (WHERE status <> 'DEAD_LETTER' AND event_type = 'notification.email.requested') AS "lak.outbox.email.pending",
                       coalesce(EXTRACT(EPOCH FROM (? - min(created_at) FILTER (WHERE status <> 'DEAD_LETTER')))::bigint, 0)
                           AS "lak.outbox.oldest.seconds"
                FROM outbox_events WHERE status IN ('PENDING', 'PROCESSING', 'DEAD_LETTER')
                """, now.atOffset(ZoneOffset.UTC));
    }
}
