package com.lak.moviebooking.booking.infrastructure;
import java.util.UUID;
import com.lak.moviebooking.cinema.application.CinemaShowtimeQuery;
import com.lak.moviebooking.showtime.application.ShowtimeBookingQuery;
import com.lak.moviebooking.voucher.application.VoucherEligibilityContext;
import org.springframework.stereotype.Component;
@Component
class BookingVoucherContextResolver {
    private final ShowtimeBookingQuery showtimes;
    private final CinemaShowtimeQuery cinemas;
    BookingVoucherContextResolver(ShowtimeBookingQuery showtimes, CinemaShowtimeQuery cinemas) {
        this.showtimes=showtimes; this.cinemas=cinemas;
    }
    VoucherEligibilityContext resolve(UUID showtimeId,long subtotal) {
        var showtime=showtimes.find(showtimeId);
        return new VoucherEligibilityContext(showtimeId,showtime.movieId(),cinemas.findAuditorium(showtime.auditoriumId()).cinemaId(),subtotal);
    }
}
