package com.lak.moviebooking.common.observability;

import java.util.EnumMap;
import java.util.Map;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class OperationalCounters {

    public enum Event {
        HOLD_CREATED("lak.hold.created"),
        HOLD_EXPIRED("lak.hold.expired"),
        PAYMENT_CREATED("lak.payment.created"),
        PAYMENT_CONFIRMED("lak.payment.confirmed"),
        PAYMENT_LATE("lak.payment.late");

        private final String metric;

        Event(String metric) {
            this.metric = metric;
        }
    }

    private final Map<Event, Counter> counters = new EnumMap<>(Event.class);

    public OperationalCounters(MeterRegistry registry) {
        for (Event event : Event.values()) {
            counters.put(event, registry.counter(event.metric));
        }
    }

    /** Count committed transitions, including a late payment only on its first accepted callback. */
    public void afterCommit(Event event) {
        Counter counter = counters.get(event);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                counter.increment();
            }
        });
    }
}
