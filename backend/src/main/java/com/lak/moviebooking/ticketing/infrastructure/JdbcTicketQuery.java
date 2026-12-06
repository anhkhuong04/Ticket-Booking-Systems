package com.lak.moviebooking.ticketing.infrastructure;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.ticketing.application.TicketBookingSummary;
import com.lak.moviebooking.ticketing.application.TicketLookup;
import com.lak.moviebooking.ticketing.application.TicketQuery;
import com.lak.moviebooking.ticketing.domain.TicketScanWindow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class JdbcTicketQuery implements TicketQuery {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    JdbcTicketQuery(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @Override
    public TicketLookup findByCode(String ticketCode) {
        return findOne(ticketCode, false);
    }

    @Override
    public TicketLookup findByTicketOrBookingCode(String code) {
        return findOne(code, true);
    }

    private TicketLookup findOne(String code, boolean includeBooking) {
        if (code == null || code.isBlank()) {
            throw ApplicationException.notFound("TICKET_NOT_FOUND", "Ticket was not found");
        }
        String value = code.trim();
        TicketRow row = jdbcTemplate.query("""
                SELECT ticket.id AS ticket_id,ticket.ticket_code,ticket.status AS ticket_status,ticket.issued_at,ticket.used_at,
                       booking.id AS booking_id,booking.booking_code,booking.status AS booking_status,booking.user_id,booking.created_at,
                       (SELECT payment.status FROM payments payment WHERE payment.booking_id=booking.id ORDER BY payment.created_at DESC LIMIT 1) AS payment_status,
                       (SELECT refund.status FROM refunds refund WHERE refund.booking_id=booking.id ORDER BY refund.created_at DESC LIMIT 1) AS refund_status,
                       movie.title AS movie_title,movie.poster_url,cinema.id AS cinema_id,cinema.name AS cinema_name,
                       auditorium.name AS auditorium_name,showtime.start_at,showtime.end_at,showtime.status AS showtime_status,
                       FALSE AS can_resume_payment
                FROM tickets ticket
                JOIN bookings booking ON booking.id=ticket.booking_id
                JOIN showtimes showtime ON showtime.id=booking.showtime_id
                JOIN movies movie ON movie.id=showtime.movie_id
                JOIN auditoriums auditorium ON auditorium.id=showtime.auditorium_id
                JOIN cinemas cinema ON cinema.id=auditorium.cinema_id
                WHERE ticket.ticket_code=? OR (? AND booking.booking_code=?)
                ORDER BY (ticket.ticket_code=?) DESC LIMIT 1
                """, this::mapRow, value, includeBooking, value, value).stream().findFirst()
                .orElseThrow(() -> ApplicationException.notFound("TICKET_NOT_FOUND", "Ticket was not found"));
        boolean scannable = "VALID".equals(row.ticketStatus())
                && TicketScanWindow.isOpen(row.showtimeStatus(), row.startAt(), row.endAt(), clock.instant());
        return new TicketLookup(row.ownerId(), row.cinemaId(), scannable, detail(row));
    }

    @Override
    public List<TicketBookingSummary> findBookingsForOwner(UUID userId) {
        List<TicketRow> rows = jdbcTemplate.query("""
                SELECT ticket.id AS ticket_id,ticket.ticket_code,ticket.status AS ticket_status,ticket.issued_at,ticket.used_at,
                       booking.id AS booking_id,booking.booking_code,booking.status AS booking_status,booking.user_id,booking.created_at,
                       (SELECT payment.status FROM payments payment WHERE payment.booking_id=booking.id ORDER BY payment.created_at DESC LIMIT 1) AS payment_status,
                       (SELECT refund.status FROM refunds refund WHERE refund.booking_id=booking.id ORDER BY refund.created_at DESC LIMIT 1) AS refund_status,
                       movie.title AS movie_title,movie.poster_url,cinema.id AS cinema_id,cinema.name AS cinema_name,
                       auditorium.name AS auditorium_name,showtime.start_at,showtime.end_at,showtime.status AS showtime_status,
                       (booking.status='PENDING_PAYMENT' AND booking.payment_deadline>? AND showtime.status='SCHEDULED'
                        AND COALESCE((SELECT payment.status FROM payments payment WHERE payment.booking_id=booking.id ORDER BY payment.created_at DESC LIMIT 1), 'NONE') IN ('NONE','FAILED','EXPIRED')) AS can_resume_payment
                FROM bookings booking
                JOIN showtimes showtime ON showtime.id=booking.showtime_id
                JOIN movies movie ON movie.id=showtime.movie_id
                JOIN auditoriums auditorium ON auditorium.id=showtime.auditorium_id
                JOIN cinemas cinema ON cinema.id=auditorium.cinema_id
                LEFT JOIN tickets ticket ON ticket.booking_id=booking.id
                WHERE booking.user_id=?
                ORDER BY showtime.start_at DESC,booking.created_at DESC
                """, this::mapRow, clock.instant().atOffset(ZoneOffset.UTC), userId);
        return rows.stream().map(row -> new TicketBookingSummary(row.bookingId(), row.bookingCode(), row.bookingStatus(),
                row.movieTitle(), row.posterUrl(), row.cinemaName(), row.auditoriumName(), row.startAt(), seats(row.bookingId()),
                row.ticketCode(), row.ticketStatus(), row.createdAt(), row.paymentStatus(), row.refundStatus(),
                row.showtimeStatus(), row.canResumePayment())).toList();
    }

    private TicketLookup.TicketDetailView detail(TicketRow row) {
        return new TicketLookup.TicketDetailView(row.ticketId(), row.ticketCode(), row.ticketStatus(), row.issuedAt(), row.usedAt(),
                row.bookingCode(), row.bookingStatus(), row.movieTitle(), row.posterUrl(), row.cinemaName(), row.auditoriumName(),
                row.startAt(), seats(row.bookingId()));
    }

    private List<String> seats(UUID bookingId) {
        return jdbcTemplate.query("""
                SELECT seat_label_snapshot FROM booking_items
                WHERE booking_id=? ORDER BY seat_label_snapshot,showtime_seat_id
                """, (resultSet, rowNumber) -> resultSet.getString("seat_label_snapshot"), bookingId);
    }

    private TicketRow mapRow(java.sql.ResultSet resultSet, int rowNumber) throws java.sql.SQLException {
        OffsetDateTime issuedAt = resultSet.getObject("issued_at", OffsetDateTime.class);
        OffsetDateTime usedAt = resultSet.getObject("used_at", OffsetDateTime.class);
        return new TicketRow(resultSet.getObject("ticket_id", UUID.class), resultSet.getString("ticket_code"),
                resultSet.getString("ticket_status"), issuedAt == null ? null : issuedAt.toInstant(), usedAt == null ? null : usedAt.toInstant(),
                resultSet.getObject("booking_id", UUID.class), resultSet.getString("booking_code"), resultSet.getString("booking_status"),
                resultSet.getObject("user_id", UUID.class), resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                resultSet.getString("payment_status"), resultSet.getString("refund_status"), resultSet.getString("movie_title"), resultSet.getString("poster_url"),
                resultSet.getObject("cinema_id", UUID.class), resultSet.getString("cinema_name"), resultSet.getString("auditorium_name"),
                resultSet.getObject("start_at", OffsetDateTime.class).toInstant(),
                resultSet.getObject("end_at", OffsetDateTime.class).toInstant(), resultSet.getString("showtime_status"),
                resultSet.getBoolean("can_resume_payment"));
    }

    private record TicketRow(UUID ticketId, String ticketCode, String ticketStatus, Instant issuedAt, Instant usedAt,
                             UUID bookingId, String bookingCode, String bookingStatus, UUID ownerId, Instant createdAt,
                             String paymentStatus, String refundStatus, String movieTitle,
                             String posterUrl, UUID cinemaId, String cinemaName, String auditoriumName, Instant startAt, Instant endAt,
                             String showtimeStatus, boolean canResumePayment) { }
}
