package com.lak.moviebooking.operations.infrastructure;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.operations.application.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class JdbcOperationsSearch implements OperationsSearch {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final long refundSlaHours;
    JdbcOperationsSearch(JdbcTemplate jdbc, Clock clock, @Value("${app.reporting.refund-sla-hours:24}") long refundSlaHours) {
        this.jdbc=jdbc; this.clock=clock; this.refundSlaHours=refundSlaHours;
    }

    @Override public OperationsPage<AdminBookingView> bookings(OperationsCriteria f, Set<UUID> scope) {
        List<Object> args = scope(scope);
        args.addAll(Arrays.asList(f.status(),f.status(),f.cinemaId(),f.cinemaId(),f.date(),f.date(),blank(f.query()),like(f.query()),like(f.query()),like(f.query())));
        String exception = exception(f.exception(), args);
        return page("""
                SELECT b.id,b.booking_code,u.full_name,u.email,c.id,c.name,m.title,st.start_at,b.total_amount,b.status,b.created_at
                FROM bookings b JOIN users u ON u.id=b.user_id JOIN showtimes st ON st.id=b.showtime_id
                JOIN auditoriums a ON a.id=st.auditorium_id JOIN cinemas c ON c.id=a.cinema_id JOIN movies m ON m.id=st.movie_id
                WHERE (c.id=ANY(CAST(? AS uuid[])) OR ?) AND (CAST(? AS text) IS NULL OR b.status=?)
                AND (CAST(? AS uuid) IS NULL OR c.id=?) AND (CAST(? AS date) IS NULL OR (st.start_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date=?)
                AND (CAST(? AS text) IS NULL OR b.booking_code ILIKE ? OR u.email ILIKE ? OR COALESCE(u.phone,'') ILIKE ?)
                AND (
                """ + exception + ")", "b.created_at DESC,b.id DESC", args, f,
                (r,n)->new AdminBookingView(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4),r.getObject(5,UUID.class),r.getString(6),r.getString(7),instant(r,8),r.getLong(9),r.getString(10),instant(r,11)));
    }

    @Override public AdminBookingDetail detail(String bookingCode, Set<UUID> scope) {
        var booking = jdbc.query("""
                SELECT b.id,b.booking_code,u.full_name,u.email,c.id,c.name,m.title,st.start_at,b.total_amount,b.status,b.created_at
                FROM bookings b JOIN users u ON u.id=b.user_id JOIN showtimes st ON st.id=b.showtime_id
                JOIN auditoriums a ON a.id=st.auditorium_id JOIN cinemas c ON c.id=a.cinema_id JOIN movies m ON m.id=st.movie_id
                WHERE b.booking_code=? AND (c.id=ANY(CAST(? AS uuid[])) OR ?)
                """, (r,n)->new AdminBookingView(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4),r.getObject(5,UUID.class),r.getString(6),r.getString(7),instant(r,8),r.getLong(9),r.getString(10),instant(r,11)),
                bookingCode, "{"+scope.stream().map(UUID::toString).collect(java.util.stream.Collectors.joining(","))+"}", scope.isEmpty()).stream().findFirst()
                .orElseThrow(()->com.lak.moviebooking.common.application.error.ApplicationException.notFound("ADMIN_BOOKING_NOT_FOUND","Booking was not found"));
        long[] totals = jdbc.queryForObject("SELECT subtotal,discount_amount,service_fee FROM bookings WHERE id=?", (r,n)->new long[]{r.getLong(1),r.getLong(2),r.getLong(3)}, booking.id());
        var seats = jdbc.query("SELECT seat_label_snapshot,seat_type_snapshot,unit_price FROM booking_items WHERE booking_id=? ORDER BY seat_label_snapshot,id", (r,n)->new AdminBookingDetail.Seat(r.getString(1),r.getString(2),r.getLong(3)), booking.id());
        var payments = jdbc.query("SELECT id,provider,provider_transaction_id,amount,status,created_at,paid_at FROM payments WHERE booking_id=? ORDER BY created_at DESC,id DESC LIMIT 101", (r,n)->new AdminPaymentView(r.getObject(1,UUID.class),booking.bookingCode(),booking.cinemaId(),booking.cinemaName(),r.getString(2),r.getString(3),r.getLong(4),r.getString(5),instant(r,6),instant(r,7)), booking.id());
        var refunds = jdbc.query("SELECT id,amount,reason,status,attempt_count,requested_at,refunded_at FROM refunds WHERE booking_id=? ORDER BY requested_at DESC,id DESC LIMIT 101", (r,n)->new AdminRefundView(r.getObject(1,UUID.class),booking.bookingCode(),booking.cinemaId(),booking.cinemaName(),r.getLong(2),r.getString(3),r.getString(4),r.getInt(5),instant(r,6),instant(r,7)), booking.id());
        var tickets = jdbc.query("SELECT DISTINCT status FROM tickets WHERE booking_id=? ORDER BY status", (r,n)->r.getString(1), booking.id());
        return new AdminBookingDetail(booking,totals[0],totals[1],totals[2],seats,payments.stream().limit(100).toList(),refunds.stream().limit(100).toList(),payments.size()>100,refunds.size()>100,tickets);
    }

    @Override public OperationsPage<AdminPaymentView> payments(OperationsCriteria f, Set<UUID> scope) {
        List<Object> args=scope(scope);
        args.addAll(Arrays.asList(f.status(),f.status(),f.cinemaId(),f.cinemaId(),f.date(),f.date(),blank(f.query()),like(f.query()),like(f.query())));
        return page("""
                SELECT p.id,b.booking_code,c.id,c.name,p.provider,p.provider_transaction_id,p.amount,p.status,p.created_at,p.paid_at
                FROM payments p JOIN bookings b ON b.id=p.booking_id JOIN showtimes st ON st.id=b.showtime_id
                JOIN auditoriums a ON a.id=st.auditorium_id JOIN cinemas c ON c.id=a.cinema_id
                WHERE (c.id=ANY(CAST(? AS uuid[])) OR ?) AND (CAST(? AS text) IS NULL OR p.status=?)
                AND (CAST(? AS uuid) IS NULL OR c.id=?) AND (CAST(? AS date) IS NULL OR (p.created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date=?)
                AND (CAST(? AS text) IS NULL OR b.booking_code ILIKE ? OR p.provider_transaction_id ILIKE ?)
                """, "p.created_at DESC,p.id DESC",args,f,
                (r,n)->new AdminPaymentView(r.getObject(1,UUID.class),r.getString(2),r.getObject(3,UUID.class),r.getString(4),r.getString(5),r.getString(6),r.getLong(7),r.getString(8),instant(r,9),instant(r,10)));
    }

    @Override public OperationsPage<AdminRefundView> refunds(OperationsCriteria f, Set<UUID> scope) {
        List<Object> args=scope(scope);
        args.addAll(Arrays.asList(f.status(),f.status(),f.cinemaId(),f.cinemaId(),f.date(),f.date(),f.overdue(),at(clock.instant().minusSeconds(refundSlaHours*3600)),blank(f.query()),like(f.query())));
        return page("""
                SELECT r.id,b.booking_code,c.id,c.name,r.amount,r.reason,r.status,r.attempt_count,r.requested_at,r.refunded_at
                FROM refunds r JOIN bookings b ON b.id=r.booking_id JOIN showtimes st ON st.id=b.showtime_id
                JOIN auditoriums a ON a.id=st.auditorium_id JOIN cinemas c ON c.id=a.cinema_id
                WHERE (c.id=ANY(CAST(? AS uuid[])) OR ?) AND (CAST(? AS text) IS NULL OR r.status=?)
                AND (CAST(? AS uuid) IS NULL OR c.id=?) AND (CAST(? AS date) IS NULL OR (r.requested_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date=?)
                AND (?=FALSE OR (r.status='REQUESTED' AND r.requested_at<?)) AND (CAST(? AS text) IS NULL OR b.booking_code ILIKE ?)
                """, "r.requested_at DESC,r.id DESC",args,f,
                (r,n)->new AdminRefundView(r.getObject(1,UUID.class),r.getString(2),r.getObject(3,UUID.class),r.getString(4),r.getLong(5),r.getString(6),r.getString(7),r.getInt(8),instant(r,9),instant(r,10)));
    }

    @Override public OperationsPage<AdminUserView> users(OperationsCriteria f) {
        return page("""
                SELECT u.id,u.full_name,u.email,u.phone,u.status,u.created_at,
                COALESCE(array_agg(DISTINCT role.code) FILTER (WHERE role.code IS NOT NULL),'{}'),
                COALESCE(array_agg(DISTINCT c.name) FILTER (WHERE c.name IS NOT NULL),'{}')
                FROM users u LEFT JOIN user_roles ur ON ur.user_id=u.id LEFT JOIN roles role ON role.id=ur.role_id
                LEFT JOIN staff_cinema_assignments sca ON sca.user_id=u.id LEFT JOIN cinemas c ON c.id=sca.cinema_id
                WHERE (CAST(? AS text) IS NULL OR u.full_name ILIKE ? OR u.email ILIKE ? OR COALESCE(u.phone,'') ILIKE ?)
                AND (CAST(? AS text) IS NULL OR u.status=?)
                AND (CAST(? AS text) IS NULL OR EXISTS (SELECT 1 FROM user_roles ur2 JOIN roles r2 ON r2.id=ur2.role_id WHERE ur2.user_id=u.id AND r2.code=?))
                GROUP BY u.id
                """, "u.created_at DESC,u.id DESC",new ArrayList<>(Arrays.asList(blank(f.query()),like(f.query()),like(f.query()),like(f.query()),f.status(),f.status(),f.role(),f.role())),f,
                (r,n)->new AdminUserView(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4),r.getString(5),List.of((String[])r.getArray(7).getArray()),List.of((String[])r.getArray(8).getArray()),instant(r,6)));
    }

    private <T> OperationsPage<T> page(String sql,String order,List<Object> args,OperationsCriteria f,RowMapper<T> mapper) {
        long total=jdbc.queryForObject("SELECT count(*) FROM ("+sql+") matched",Long.class,args.toArray());
        List<Object> paged=new ArrayList<>(args); paged.add(f.size()); paged.add((long)f.page()*f.size());
        List<T> content=jdbc.query(sql+" ORDER BY "+order+" LIMIT ? OFFSET ?",mapper,paged.toArray());
        return new OperationsPage<>(content,f.page(),f.size(),total,Math.toIntExact((total+f.size()-1)/f.size()));
    }
    private List<Object> scope(Set<UUID> scope) { return new ArrayList<>(List.of("{"+String.join(",",scope.stream().map(UUID::toString).toList())+"}",scope.isEmpty())); }
    private String exception(String value,List<Object> args) {
        if(value==null || value.isBlank())return "TRUE";
        return switch(value) {
            case "PAYMENT_REVIEW" -> "b.status='PAYMENT_REVIEW'";
            case "OVERDUE_PAYMENT" -> {args.add(at(clock.instant())); yield "b.status='PENDING_PAYMENT' AND b.payment_deadline<?";}
            case "OVERDUE_REFUND" -> {args.add(at(clock.instant().minusSeconds(refundSlaHours*3600))); yield "b.status='REFUND_PENDING' AND EXISTS (SELECT 1 FROM refunds r WHERE r.booking_id=b.id AND r.status='REQUESTED' AND r.requested_at<?)";}
            case "REFUND_FAILED" -> "EXISTS (SELECT 1 FROM refunds r WHERE r.booking_id=b.id AND r.status='REFUND_FAILED')";
            case "CANCELLED_SHOWTIME" -> "st.status='CANCELLED' AND b.status IN ('PAID','PAYMENT_REVIEW','REFUND_PENDING')";
            case "PAID_WITHOUT_TICKET" -> "b.status='PAID' AND NOT EXISTS (SELECT 1 FROM tickets t WHERE t.booking_id=b.id)";
            default -> throw new IllegalArgumentException("Invalid operational exception");
        };
    }
    private String blank(String s){return s==null||s.isBlank()?null:s.trim();}
    private String like(String s){return "%"+(s==null?"":s.trim())+"%";}
    private OffsetDateTime at(Instant t){return t.atOffset(ZoneOffset.UTC);}
    private Instant instant(java.sql.ResultSet r,int column)throws java.sql.SQLException {var value=r.getObject(column,OffsetDateTime.class);return value==null?null:value.toInstant();}
}
