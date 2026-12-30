package com.conversor.pedra.media.tools.media.domain;

import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

public record MediaJob(
        UUID jobId,
        String videoId,
        MediaFormat format,
        MediaQuality quality,
        JobStatus status,
        int progressPercent,
        String filename,
        Path filePath,
        Long fileSizeBytes,
        Integer durationSeconds,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        Instant expiresAt,
        String errorCode
) {
    public static MediaJob queued(UUID jobId, String videoId, MediaFormat format, MediaQuality quality, String filename, int durationSeconds) {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.QUEUED, 0, filename, null, null,
                durationSeconds, Instant.now(), null, null, null, null);
    }

    public MediaJob markDownloading(int progress) {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.DOWNLOADING, progress, filename, filePath, fileSizeBytes,
                durationSeconds, createdAt, startedAt != null ? startedAt : Instant.now(), null, null, null);
    }

    public MediaJob markConverting(int progress) {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.CONVERTING, progress, filename, filePath, fileSizeBytes,
                durationSeconds, createdAt, startedAt != null ? startedAt : Instant.now(), null, null, null);
    }

    public MediaJob markReady(Path outputFile, long sizeBytes, Instant expiresAt) {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.READY, 100, filename, outputFile, sizeBytes,
                durationSeconds, createdAt, startedAt, Instant.now(), expiresAt, null);
    }

    public MediaJob markFailed(String errorCode) {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.FAILED, progressPercent, filename, null, null,
                durationSeconds, createdAt, startedAt, Instant.now(), null, errorCode);
    }

    public MediaJob markExpired() {
        return new MediaJob(jobId, videoId, format, quality, JobStatus.EXPIRED, progressPercent, filename, null, null,
                durationSeconds, createdAt, startedAt, completedAt, expiresAt, null);
    }

    public MediaJob withExpiresAt(Instant newExpiresAt) {
        return new MediaJob(jobId, videoId, format, quality, status, progressPercent, filename, filePath, fileSizeBytes,
                durationSeconds, createdAt, startedAt, completedAt, newExpiresAt, errorCode);
    }
}