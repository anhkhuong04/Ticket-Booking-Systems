package com.lak.moviebooking.showtime.infrastructure;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.showtime.application.ShowtimeBookingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
@Component
class JdbcShowtimeBookingQuery implements ShowtimeBookingQuery {
    private final JdbcTemplate jdbc;
    JdbcShowtimeBookingQuery(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    @Override
    public Context find(UUID showtimeId) {
        return jdbc.query("SELECT movie_id,auditorium_id,status,sales_close_at,start_at FROM showtimes WHERE id=?",
                (r,n)->new Context(r.getObject("movie_id",UUID.class),r.getObject("auditorium_id",UUID.class),
                        r.getString("status"),r.getObject("sales_close_at",OffsetDateTime.class).toInstant(),r.getObject("start_at",OffsetDateTime.class).toInstant()),showtimeId)
                .stream().findFirst().orElseThrow(() -> ApplicationException.notFound("SHOWTIME_NOT_FOUND","Showtime was not found"));
    }
}
