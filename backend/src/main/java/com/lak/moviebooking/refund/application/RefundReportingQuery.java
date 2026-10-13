package com.lak.moviebooking.refund.application;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
public interface RefundReportingQuery {
    List<RefundFact> refunded(Set<UUID> bookingIds, Instant from, Instant to);
    Map<UUID, Flags> flags(Set<UUID> bookingIds, Instant overdueBefore);
    record RefundFact(UUID bookingId, LocalDate date, long amount) { }
    record Flags(boolean overdue, boolean failed) { }
}
