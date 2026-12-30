package com.conversor.pedra.media.shared.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pedra.newsletter")
public record NewsletterProperties(
        @NotBlank String provider,
        @NotBlank @Email String fromEmail,
        @NotBlank String fromName,
        @NotBlank String publicBaseUrl,
        @NotBlank String ipHashSalt,
        String resendApiKey
) {}