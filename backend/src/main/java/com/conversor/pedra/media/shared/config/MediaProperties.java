package com.conversor.pedra.media.shared.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

@Validated
@ConfigurationProperties(prefix = "pedra.media")
public record MediaProperties(
        @NotBlank String workDir,
        @NotBlank String ytDlpBinary,
        @NotBlank String ffmpegBinary,
        @Min(60) int maxDurationSeconds,
        @Min(10) int maxFileSizeMb,
        @Min(1) int maxConcurrentJobs,
        @Min(1) int maxQueuedJobs,
        @Min(5) int inspectTimeoutSeconds,
        @Min(30) int conversionTimeoutSeconds,
        @Min(1) int fileTtlMinutes,
        @Min(256) long minFreeDiskMb
) {
    public Path workDirPath() {
        return Path.of(workDir).toAbsolutePath().normalize();
    }
}