package com.lak.moviebooking.booking.infrastructure;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.booking.application.BookingReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcBookingReportingQuery implements BookingReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcBookingReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    @Override public List<BookingFact> batch(Set<UUID> showtimes, UUID voucherId, UUID after, int limit) {
        if(limit<1 || limit>500 || showtimes!=null && showtimes.size()>500) throw new IllegalArgumentException("Invalid reporting batch");
        if(showtimes!=null && showtimes.isEmpty()) return List.of();
        var args=new MapSqlParameterSource("limit",limit); String where="TRUE";
        if(showtimes!=null) { where+=" AND b.showtime_id IN (:showtimes)";args.addValue("showtimes",showtimes); }
        if(voucherId!=null) { where+=" AND b.voucher_id=:voucher";args.addValue("voucher",voucherId); }
        if(after!=null) { where+=" AND b.id>:after";args.addValue("after",after); }
        return jdbc.query("SELECT b.id,b.showtime_id,b.voucher_id,b.discount_amount,b.status,b.payment_deadline,(SELECT count(*) FROM booking_items item WHERE item.booking_id=b.id) AS seats FROM bookings b WHERE "+where+" ORDER BY b.id LIMIT :limit",args,(r,n)->new BookingFact(r.getObject("id",UUID.class),r.getObject("showtime_id",UUID.class),r.getObject("voucher_id",UUID.class),r.getLong("discount_amount"),r.getLong("seats"),r.getString("status"),r.getObject("payment_deadline",OffsetDateTime.class).toInstant()));
    }
}
