package com.lak.moviebooking.voucher.application;

import java.util.UUID;

public record VoucherEligibilityContext(UUID showtimeId, UUID movieId, UUID cinemaId, long subtotal) {
    public VoucherEligibilityContext {
        if (showtimeId == null || movieId == null || cinemaId == null || subtotal <= 0)
            throw new IllegalArgumentException("Invalid server voucher context");
    }
}
