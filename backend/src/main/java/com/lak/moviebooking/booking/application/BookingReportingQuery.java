package com.lak.moviebooking.booking.application;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
public interface BookingReportingQuery {
    List<BookingFact> batch(Set<UUID> showtimeIds, UUID voucherId, UUID after, int limit);
    record BookingFact(UUID id, UUID showtimeId, UUID voucherId, long discountAmount, long seats, String status, Instant paymentDeadline) { }
}
