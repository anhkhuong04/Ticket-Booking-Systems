package com.lak.moviebooking.common.observability;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;

public interface OperationalGaugeSource {

    String name();

    Map<String, Long> sample(Instant now);

    static JdbcTemplate boundedJdbc(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.setQueryTimeout(5);
        return jdbc;
    }

    static Map<String, Long> read(JdbcTemplate jdbc, String sql, Object... parameters) {
        return jdbc.queryForObject(sql, (row, index) -> {
            var values = new LinkedHashMap<String, Long>();
            var columns = row.getMetaData();
            for (int column = 1; column <= columns.getColumnCount(); column++) {
                values.put(columns.getColumnLabel(column), row.getLong(column));
            }
            return values;
        }, parameters);
    }
}
