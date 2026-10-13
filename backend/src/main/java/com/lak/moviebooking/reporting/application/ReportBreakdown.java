package com.lak.moviebooking.reporting.application;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record ReportBreakdown(String groupBy, ReportTotals totals, Instant asOf, List<Row> content,
                              int page, int size, long totalElements, int totalPages) {
    public record Row(String key, String label, UUID movieId, UUID cinemaId, UUID showtimeId, Instant startAt,
                      long grossRevenue, long refundedAmount, long netRevenue, long bookings, long seatsSold,
                      long soldSeats, long capacity, Long occupancyPercent) { }
}
