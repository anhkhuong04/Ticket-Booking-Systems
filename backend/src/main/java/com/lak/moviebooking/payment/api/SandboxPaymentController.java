package com.lak.moviebooking.payment.api;

import java.util.UUID;

import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.payment.application.PaymentManagement;
import com.lak.moviebooking.payment.application.PaymentView;
import com.lak.moviebooking.payment.application.SandboxPaymentSimulation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("(local | test) & !prod")
@ConditionalOnProperty(name = "app.payment.sandbox.simulation-enabled", havingValue = "true")
@RequestMapping("/api/payments/sandbox/{paymentId}/simulation")
class SandboxPaymentController {

    private final PaymentManagement payments;
    private final SandboxPaymentSimulation simulation;

    SandboxPaymentController(PaymentManagement payments, SandboxPaymentSimulation simulation) {
        this.payments = payments;
        this.simulation = simulation;
    }

    @GetMapping
    PaymentView find(@AuthenticationPrincipal AuthenticatedPrincipal principal, @PathVariable UUID paymentId) {
        return payments.find(principal.userId(), paymentId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@AuthenticationPrincipal AuthenticatedPrincipal principal, @PathVariable UUID paymentId) {
        simulation.confirm(principal.userId(), paymentId);
    }
}
