package com.lak.moviebooking.payment.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.lak.moviebooking.payment.application.PaymentManagement;
import com.lak.moviebooking.payment.application.SandboxPaymentSimulation;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

class SandboxPaymentControllerTests {

    @Test
    void registersSimulationOnlyWhenEnabledInLocalOrTest() {
        assertThat(isAvailable(true, "local")).isTrue();
        assertThat(isAvailable(true, "test")).isTrue();
        assertThat(isAvailable(false, "local")).isFalse();
        assertThat(isAvailable(true, "staging")).isFalse();
        assertThat(isAvailable(true, "local", "prod")).isFalse();
    }

    private boolean isAvailable(boolean enabled, String... profiles) {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles(profiles);
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                    "app.payment.sandbox.simulation-enabled=" + enabled);
            context.registerBean(PaymentManagement.class, () -> mock(PaymentManagement.class));
            context.registerBean(SandboxPaymentSimulation.class, () -> mock(SandboxPaymentSimulation.class));
            context.register(SandboxPaymentController.class);
            context.refresh();
            return !context.getBeansOfType(SandboxPaymentController.class).isEmpty();
        }
    }
}
