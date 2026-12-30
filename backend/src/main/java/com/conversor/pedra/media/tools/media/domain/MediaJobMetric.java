package com.conversor.pedra.media.tools.media.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "media_job_metrics")
public class MediaJobMetric {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 10)
    private MediaFormat format;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality", nullable = false, length = 10)
    private MediaQuality quality;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "processing_ms")
    private Long processingMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "final_status", nullable = false, length = 20)
    private JobStatus finalStatus;

    @Column(name = "error_code", length = 50)
    private String errorCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MediaJobMetric() {}

    public MediaJobMetric(UUID id, MediaFormat format, MediaQuality quality, Integer durationSeconds,
                          Long fileSizeBytes, Long processingMs, JobStatus finalStatus, String errorCode, Instant createdAt) {
        this.id = id;
        this.format = format;
        this.quality = quality;
        this.durationSeconds = durationSeconds;
        this.fileSizeBytes = fileSizeBytes;
        this.processingMs = processingMs;
        this.finalStatus = finalStatus;
        this.errorCode = errorCode;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
}