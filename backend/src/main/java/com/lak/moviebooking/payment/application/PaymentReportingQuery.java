package com.lak.moviebooking.payment.application;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
public interface PaymentReportingQuery {
    List<PaidFact> paid(Set<UUID> bookingIds, Instant from, Instant to);
    record PaidFact(UUID bookingId, LocalDate date, long amount) { }
}
