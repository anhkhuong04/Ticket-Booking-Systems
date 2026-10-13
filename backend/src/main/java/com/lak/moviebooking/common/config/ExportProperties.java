package com.lak.moviebooking.common.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix="app.export")
public record ExportProperties(@Min(1) @Max(30) int timeoutSeconds) { }
