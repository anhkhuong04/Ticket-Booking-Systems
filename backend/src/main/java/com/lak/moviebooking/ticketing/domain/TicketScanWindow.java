package com.lak.moviebooking.ticketing.domain;

import java.time.Instant;

public final class TicketScanWindow {

    private TicketScanWindow() {}

    public static boolean isOpen(String showtimeStatus, Instant start, Instant end, Instant now) {
        return "SCHEDULED".equals(showtimeStatus) && !now.isBefore(start) && now.isBefore(end);
    }
}
