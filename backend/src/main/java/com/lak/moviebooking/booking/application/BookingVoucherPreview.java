package com.lak.moviebooking.booking.application;
import java.time.Instant;
import java.util.UUID;
public interface BookingVoucherPreview {
    Result preview(UUID userId,UUID holdId,String code);
    record Result(String voucherCode,long subtotal,long discountAmount,long serviceFee,long totalAmount,Instant serverNow) { }
}
