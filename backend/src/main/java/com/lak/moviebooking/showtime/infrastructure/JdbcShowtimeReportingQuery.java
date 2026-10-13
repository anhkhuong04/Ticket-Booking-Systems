package com.lak.moviebooking.showtime.infrastructure;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.showtime.application.ShowtimeReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcShowtimeReportingQuery implements ShowtimeReportingQuery {
    private static final String COUNTS=" LEFT JOIN LATERAL (SELECT count(*) FILTER(WHERE status='SOLD') AS sold,count(*) FILTER(WHERE status<>'BLOCKED') AS capacity FROM showtime_seats WHERE showtime_id=s.id AND s.status='SCHEDULED' AND s.start_at>=:from AND s.start_at<:to) counts ON TRUE ";
    private static final RowMapper<ShowtimeFact> MAP=(r,n)->new ShowtimeFact(r.getObject("id",UUID.class),r.getObject("movie_id",UUID.class),r.getObject("auditorium_id",UUID.class),r.getObject("start_at",OffsetDateTime.class).toInstant(),r.getString("status"),r.getLong("sold"),r.getLong("capacity"));
    private final NamedParameterJdbcTemplate jdbc;
    JdbcShowtimeReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    private MapSqlParameterSource args(Instant from, Instant to) { return new MapSqlParameterSource("from",from.atOffset(ZoneOffset.UTC)).addValue("to",to.atOffset(ZoneOffset.UTC)); }
    @Override public List<ShowtimeFact> batch(UUID movie, Set<UUID> rooms, UUID after, boolean desc, int limit, Instant from, Instant to) {
        if(limit<1 || limit>500 || rooms!=null && rooms.size()>500) throw new IllegalArgumentException("Invalid reporting batch");if(rooms!=null && rooms.isEmpty()) return List.of();
        var args=args(from,to).addValue("limit",limit);String where="TRUE";
        if(movie!=null) { where+=" AND movie_id=:movie";args.addValue("movie",movie); }
        if(rooms!=null) { where+=" AND auditorium_id IN (:rooms)";args.addValue("rooms",rooms); }
        if(after!=null) { where+=" AND id"+(desc?"<":">")+":after";args.addValue("after",after); }
        return jdbc.query("WITH selected AS (SELECT id,movie_id,auditorium_id,start_at,status FROM showtimes WHERE "+where+" ORDER BY id "+(desc?"DESC":"ASC")+" LIMIT :limit) SELECT s.*,counts.sold,counts.capacity FROM selected s"+COUNTS+" ORDER BY s.id "+(desc?"DESC":"ASC"),args,MAP);
    }
    @Override public List<ShowtimeFact> find(Set<UUID> ids, Instant from, Instant to) {
        if(ids.isEmpty()) return List.of();if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");
        return jdbc.query("SELECT s.id,s.movie_id,s.auditorium_id,s.start_at,s.status,counts.sold,counts.capacity FROM showtimes s"+COUNTS+" WHERE s.id IN (:ids)",args(from,to).addValue("ids",ids),MAP);
    }
}
