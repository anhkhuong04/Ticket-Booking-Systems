package com.lak.moviebooking.operations.application;

import java.util.Set;
import java.util.UUID;

public interface OperationsSearch {
    AdminBookingDetail detail(String bookingCode, Set<UUID> cinemaScope);
    OperationsPage<AdminBookingView> bookings(OperationsCriteria criteria, Set<UUID> scope);
    OperationsPage<AdminPaymentView> payments(OperationsCriteria criteria, Set<UUID> scope);
    OperationsPage<AdminRefundView> refunds(OperationsCriteria criteria, Set<UUID> scope);
    OperationsPage<AdminUserView> users(OperationsCriteria criteria);
}
