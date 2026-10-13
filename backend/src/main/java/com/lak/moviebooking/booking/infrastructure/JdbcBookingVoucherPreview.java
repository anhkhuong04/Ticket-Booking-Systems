package com.lak.moviebooking.booking.infrastructure;
import java.time.Clock;
import java.util.UUID;
import com.lak.moviebooking.booking.application.BookingVoucherPreview;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.showtime.application.ShowtimeSeatInventory;
import com.lak.moviebooking.voucher.application.VoucherPreview;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
@Service
class JdbcBookingVoucherPreview implements BookingVoucherPreview {
    private final SeatHoldManagement holds;
    private final ShowtimeSeatInventory seats;
    private final BookingVoucherContextResolver contexts;
    private final VoucherPreview vouchers;
    private final Clock clock;
    JdbcBookingVoucherPreview(SeatHoldManagement holds,ShowtimeSeatInventory seats,BookingVoucherContextResolver contexts,VoucherPreview vouchers,Clock clock) {
        this.holds=holds; this.seats=seats; this.contexts=contexts; this.vouchers=vouchers; this.clock=clock;
    }
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Result preview(UUID userId,UUID holdId,String code) {
        var hold=holds.find(userId,holdId);
        if (!"ACTIVE".equals(hold.status())) throw ApplicationException.businessRule("SEAT_HOLD_NOT_ACTIVE","Seat hold is no longer active");
        long subtotal=0;
        try { for(var seat:seats.readForVoucherPreview(hold.showtimeId(),hold.showtimeSeatIds(),hold.id(),clock.instant()))
            subtotal=Math.addExact(subtotal,seat.unitPrice()); }
        catch(ArithmeticException e) { throw ApplicationException.businessRule("BOOKING_TOTAL_INVALID","Booking total is invalid"); }
        var evaluation=vouchers.preview(userId,code,contexts.resolve(hold.showtimeId(),subtotal));
        return new Result(evaluation.voucherCode(),subtotal,evaluation.discountAmount(),0,subtotal-evaluation.discountAmount(),clock.instant());
    }
}
