package com.lak.moviebooking.voucher.application;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
public interface VoucherReportingQuery {
    List<VoucherFact> batch(UUID only, UUID after, boolean descending, int limit);
    Map<UUID, Lifecycle> lifecycle(Set<UUID> bookingIds, Instant from, Instant to);
    record VoucherFact(UUID id, String code) { }
    record Lifecycle(long redemptions, long restorations) { }
}
