package com.lak.moviebooking.reporting.application;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record VoucherReport(Totals totals, Instant asOf, List<Row> content, int page, int size, long totalElements, int totalPages) {
    public record Totals(long paidBookings, long paidSeats, long discountGranted, long grossRevenue,
                         long refundedAmount, long netRevenue, long redemptions, long restorations) { }
    public record Row(UUID voucherId, String code, long paidBookings, long paidSeats, long discountGranted,
                      long grossRevenue, long refundedAmount, long netRevenue, long redemptions, long restorations) { }
}
