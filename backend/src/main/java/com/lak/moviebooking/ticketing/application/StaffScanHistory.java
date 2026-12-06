package com.lak.moviebooking.ticketing.application;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface StaffScanHistory {

    Page search(Set<UUID> cinemaIds, Instant from, Instant until, int page, int size);

    record Page(List<Entry> content, long totalElements) {
        public Page {
            content = List.copyOf(content);
        }
    }

    record Entry(String ticketCode, Instant scannedAt, String scannerName, String cinemaName, String result) {}
}
