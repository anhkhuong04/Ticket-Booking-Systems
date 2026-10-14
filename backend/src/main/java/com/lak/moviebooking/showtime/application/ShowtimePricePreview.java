package com.lak.moviebooking.showtime.application;

import java.time.Instant;
import java.util.List;

public record ShowtimePricePreview(Instant endAt, Instant salesCloseAt, List<Price> prices) {
    public ShowtimePricePreview { prices = List.copyOf(prices); }
    public record Price(String seatType, long amount, String source) {}
}
