package com.lak.moviebooking.operations.application;

import java.util.List;

public record AdminBookingDetail(AdminBookingView booking, long subtotal, long discountAmount, long serviceFee,
                                 List<Seat> seats, List<AdminPaymentView> payments, List<AdminRefundView> refunds,
                                 boolean morePayments, boolean moreRefunds, List<String> ticketStatuses) {
    public AdminBookingDetail { seats=List.copyOf(seats); payments=List.copyOf(payments); refunds=List.copyOf(refunds); ticketStatuses=List.copyOf(ticketStatuses); }
    public record Seat(String label, String type, long unitPrice) {}
}
