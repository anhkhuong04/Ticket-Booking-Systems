package com.lak.moviebooking.payment.application;

import java.util.UUID;

public interface SandboxPaymentSimulation {

    void confirm(UUID userId, UUID paymentId);
}
