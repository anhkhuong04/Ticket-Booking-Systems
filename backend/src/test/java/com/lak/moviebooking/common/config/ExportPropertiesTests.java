package com.lak.moviebooking.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class ExportPropertiesTests {
    @Test void requiresAPositiveTimeoutWithinTheClientDownloadBudget() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertThat(validator.validate(new ExportProperties(1))).isEmpty();
            assertThat(validator.validate(new ExportProperties(30))).isEmpty();
            assertThat(validator.validate(new ExportProperties(0))).isNotEmpty();
            assertThat(validator.validate(new ExportProperties(31))).isNotEmpty();
        }
    }
}
