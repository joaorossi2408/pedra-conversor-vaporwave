package com.conversor.pedra.media.tools.media.api;

import com.conversor.pedra.media.tools.media.domain.JobStatus;
import com.conversor.pedra.media.tools.media.domain.MediaJob;
import java.time.Instant;
import java.util.UUID;

public record CreateJobResponse(UUID jobId, JobStatus status, Instant createdAt) {
    public static CreateJobResponse from(MediaJob job) {
        return new CreateJobResponse(job.jobId(), job.status(), job.createdAt());
    }
}