package com.lak.moviebooking.common.config;

import java.time.Duration;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        @Min(1) int holdLimit,
        Duration holdWindow,
        @Min(1) int checkoutLimit,
        Duration checkoutWindow,
        @Min(1) int webhookLimit,
        Duration webhookWindow,
        @Min(1) int scanLimit,
        Duration scanWindow,
        @Min(1) int voucherPreviewLimit,
        Duration voucherPreviewWindow,
        @Min(1) int exportLimit,
        Duration exportWindow) {

    public RateLimitProperties(int holdLimit,Duration holdWindow,int checkoutLimit,Duration checkoutWindow,
                               int webhookLimit,Duration webhookWindow,int scanLimit,Duration scanWindow) {
        this(holdLimit,holdWindow,checkoutLimit,checkoutWindow,webhookLimit,webhookWindow,scanLimit,scanWindow,
                20,Duration.ofMinutes(1),5,Duration.ofMinutes(1));
    }

    @ConstructorBinding
	public RateLimitProperties {
		if (!positive(holdWindow) || !positive(checkoutWindow) || !positive(webhookWindow) || !positive(scanWindow)
                || !positive(voucherPreviewWindow) || !positive(exportWindow)) {
			throw new IllegalArgumentException("Rate limit windows must be positive");
		}
	}

	private static boolean positive(Duration value) {
		return value != null && value.compareTo(Duration.ofSeconds(1)) >= 0;
	}
}
