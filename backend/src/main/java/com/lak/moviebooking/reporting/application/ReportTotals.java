package com.lak.moviebooking.reporting.application;
public record ReportTotals(long grossRevenue, long refundedAmount, long netRevenue, long bookings, long seatsSold,
                           long soldSeats, long capacity, Long occupancyPercent) { }
