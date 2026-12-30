package com.conversor.pedra.media.shared.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pedra.security")
public record SecurityProperties(
        boolean trustCloudflareHeader,
        @NotNull @Valid Turnstile turnstile,
        @NotNull @Valid RateLimit rateLimit
) {
    public record Turnstile(
            boolean enabled,
            String secretKey,
            @NotBlank String verifyUrl
    ) {}

    public record RateLimit(
            @Min(1) int inspectPerMinute,
            @Min(1) int jobsPerTenMinutes,
            @Min(1) int subscribePerHour,
            @Min(100) int maxTrackedIps
    ) {}
}