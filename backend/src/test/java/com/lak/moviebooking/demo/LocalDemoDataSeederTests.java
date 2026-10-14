package com.lak.moviebooking.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.Clock;

import com.lak.moviebooking.identity.application.PasswordHasher;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

class LocalDemoDataSeederTests {
    @Test
    void excludesProductionAndTestEvenWhenLocalProfileAndSeedFlagAreAlsoEnabled() {
        for (String profile : new String[] {"prod", "test"}) {
            new ApplicationContextRunner().withUserConfiguration(LocalDemoDataSeeder.class)
                    .withPropertyValues("spring.profiles.active=local," + profile, "app.demo-seed.enabled=true")
                    .run(context -> assertThat(context).doesNotHaveBean(LocalDemoDataSeeder.class));
        }
    }

    @Test
    void localSeedRemainsExplicitlyDisableable() {
        new ApplicationContextRunner().withUserConfiguration(LocalDemoDataSeeder.class)
                .withPropertyValues("spring.profiles.active=local", "app.demo-seed.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(LocalDemoDataSeeder.class));
    }

    @Test
    void validatesBcryptPasswordLengthInUtf8Bytes() {
        for (String password : new String[] {"short", "a".repeat(73), "ắ".repeat(25)}) {
            assertThatThrownBy(() -> new LocalDemoDataSeeder(mock(JdbcTemplate.class), Clock.systemUTC(), mock(PasswordHasher.class), password))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
