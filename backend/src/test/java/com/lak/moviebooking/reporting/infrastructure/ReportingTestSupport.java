package com.lak.moviebooking.reporting.infrastructure;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public abstract class ReportingTestSupport extends SeatHoldManagementIT {
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MockMvc mvc;
    @Autowired protected AccessTokenIssuer tokens;
    protected static final Instant MIDNIGHT = Instant.parse("2026-10-13T17:00:00Z");
    protected String actor(UUID id, String role) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
    protected UUID cinema(UUID showtime) { return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?",UUID.class,showtime); }
    protected UUID movie(UUID showtime) { return jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,showtime); }
    protected void startInPeriod(UUID showtime) {
        jdbc.update("UPDATE showtimes SET start_at=?,end_at=?,sales_close_at=? WHERE id=?",at(MIDNIGHT.plusSeconds(36000)),at(MIDNIGHT.plusSeconds(41400)),at(MIDNIGHT.plusSeconds(35700)),showtime);
    }
    protected UUID booking(Fixture f, List<UUID> seats, String status, long total, long discount, UUID voucher) {
        UUID hold=UUID.randomUUID(), booking=UUID.randomUUID(); Instant created=MIDNIGHT.minusSeconds(7200);
        jdbc.update("INSERT INTO seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at) VALUES(?,?,?,'CONSUMED',?,?,?,?)",hold,f.firstUserId(),f.showtimeId(),at(created.plusSeconds(600)),at(created.plusSeconds(600)),at(created),at(created));
        jdbc.update("INSERT INTO bookings(id,booking_code,user_id,showtime_id,hold_id,subtotal,discount_amount,total_amount,voucher_id,voucher_code_snapshot,status,payment_deadline,hard_deadline,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",booking,"LAK-"+booking,f.firstUserId(),f.showtimeId(),hold,total+discount,discount,total,voucher,voucher==null?null:jdbc.queryForObject("SELECT code FROM vouchers WHERE id=?",String.class,voucher),status,at(created.plusSeconds(600)),at(created.plusSeconds(600)),at(created),at(created));
        for(UUID seat:seats) jdbc.update("INSERT INTO booking_items(id,booking_id,showtime_seat_id,seat_label_snapshot,seat_type_snapshot,unit_price,created_at) VALUES(?,?,?,'A1','STANDARD',?,?)",UUID.randomUUID(),booking,seat,(total+discount)/seats.size(),at(created));
        return booking;
    }
    protected UUID payment(UUID booking,long amount,Instant paid,String status) {
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO payments(id,booking_id,provider,provider_transaction_id,amount,currency,status,paid_at,expires_at,created_at,updated_at) VALUES(?,?,'MOCK',?,?,'VND',?,?,?,?,?)",id,booking,id.toString(),amount,status,paid==null?null:at(paid),at(MIDNIGHT.plusSeconds(600)),at(MIDNIGHT),at(MIDNIGHT));
        return id;
    }
    protected void refund(UUID booking,UUID payment,long amount,Instant refunded) {
        jdbc.update("INSERT INTO refunds(id,booking_id,payment_id,provider,provider_refund_id,amount,reason,status,next_attempt_at,requested_at,refunded_at,created_at,updated_at) VALUES(?,?,?,'MOCK',?,?,'CUSTOMER_REQUEST','REFUNDED',?,?,?,?,?)",UUID.randomUUID(),booking,payment,UUID.randomUUID().toString(),amount,at(refunded),at(refunded.minusSeconds(60)),at(refunded),at(refunded.minusSeconds(60)),at(refunded));
    }
    protected OffsetDateTime at(Instant value) { return value.atOffset(ZoneOffset.UTC); }
}
