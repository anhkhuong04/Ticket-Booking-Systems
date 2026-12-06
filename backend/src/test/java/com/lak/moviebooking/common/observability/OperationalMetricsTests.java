package com.lak.moviebooking.common.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.lak.moviebooking.common.observability.OperationalCounters.Event;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class OperationalMetricsTests {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    @AfterEach
    void closeRegistry() {
        registry.close();
    }

    @Test
    void countsTransitionsOnlyAfterCommit() {
        var counters = new OperationalCounters(registry);
        var meter = registry.counter("lak.payment.late");

        TransactionSynchronizationManager.initSynchronization();
        try {
            counters.afterCommit(Event.PAYMENT_LATE);
            assertThat(meter.count()).isZero();
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(callback -> callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(meter.count()).isZero();

        TransactionSynchronizationManager.initSynchronization();
        try {
            counters.afterCommit(Event.PAYMENT_LATE);
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(meter.count()).isEqualTo(1);
    }

    @Test
    void failedSampleKeepsLastValueAndTimestampButDoesNotBlockOtherSources() {
        Instant instant = Instant.parse("2026-12-06T12:00:00Z");
        Instant next = instant.plusSeconds(30);
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(instant, instant, next, next);
        var broken = mock(OperationalGaugeSource.class);
        when(broken.name()).thenReturn("payment");
        when(broken.sample(any()))
                .thenReturn(Map.of("lak.payment.awaiting.callback", 2L))
                .thenThrow(new DataAccessResourceFailureException("unavailable"));
        var healthy = mock(OperationalGaugeSource.class);
        when(healthy.name()).thenReturn("hold");
        when(healthy.sample(any())).thenReturn(Map.of("lak.hold.active", 1L), Map.of("lak.hold.active", 0L));

        var sampler = new OperationalGaugeSampler(List.of(broken, healthy), registry, clock);
        sampler.sample();
        sampler.sample();

        assertThat(registry.get("lak.payment.awaiting.callback").gauge().value()).isEqualTo(2);
        assertThat(registry.get("lak.ops.last.sample").tag("source", "payment").gauge().value()).isEqualTo(instant.getEpochSecond());
        assertThat(registry.get("lak.hold.active").gauge().value()).isZero();
        assertThat(registry.get("lak.ops.last.sample").tag("source", "hold").gauge().value()).isEqualTo(next.getEpochSecond());
    }
}
