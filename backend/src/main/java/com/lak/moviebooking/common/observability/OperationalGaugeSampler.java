package com.lak.moviebooking.common.observability;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.observability.enabled", havingValue = "true")
class OperationalGaugeSampler {

    private static final Logger LOGGER = LoggerFactory.getLogger(OperationalGaugeSampler.class);
    private final List<OperationalGaugeSource> sources;
    private final MeterRegistry registry;
    private final Clock clock;
    private final Map<String, AtomicLong> gauges = new HashMap<>();
    private final Map<String, AtomicLong> lastSample = new HashMap<>();

    OperationalGaugeSampler(List<OperationalGaugeSource> sources, MeterRegistry registry, Clock clock) {
        this.sources = List.copyOf(sources);
        this.registry = registry;
        this.clock = clock;
        for (OperationalGaugeSource source : sources) {
            AtomicLong timestamp = new AtomicLong();
            lastSample.put(source.name(), timestamp);
            Gauge.builder("lak.ops.last.sample", timestamp, AtomicLong::get)
                    .baseUnit("seconds").tag("source", source.name()).register(registry);
        }
    }

    @Bean(defaultCandidate = false)
    static ThreadPoolTaskScheduler operationalMetricsScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("operational-metrics-");
        return scheduler;
    }

    @Scheduled(fixedDelayString = "${app.observability.sample-interval:30s}", scheduler = "operationalMetricsScheduler")
    void sample() {
        for (OperationalGaugeSource source : sources) {
            Instant now = clock.instant();
            try {
                source.sample(now).forEach((name, value) -> gauges.computeIfAbsent(name,
                        metric -> registry.gauge(metric, new AtomicLong())).set(value));
                lastSample.get(source.name()).set(now.getEpochSecond());
            } catch (DataAccessException error) {
                LOGGER.warn("Operational metrics sample failed source={} error={}", source.name(), error.getClass().getSimpleName());
            }
        }
    }
}
