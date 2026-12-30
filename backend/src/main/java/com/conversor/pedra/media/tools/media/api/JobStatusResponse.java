package com.conversor.pedra.media.tools.media.api;

import com.conversor.pedra.media.tools.media.domain.JobStatus;
import com.conversor.pedra.media.tools.media.domain.MediaJob;
import java.time.Instant;
import java.util.UUID;

public record JobStatusResponse(
        UUID jobId,
        JobStatus status,
        int progressPercent,
        String filename,
        String downloadUrl,
        Instant expiresAt,
        String errorCode
) {
    public static JobStatusResponse from(MediaJob job) {
        String downloadUrl = (job.status() == JobStatus.READY)
                ? "/api/v1/tools/media/jobs/" + job.jobId() + "/download"
                : null;
        return new JobStatusResponse(
                job.jobId(), job.status(), job.progressPercent(),
                job.filename(), downloadUrl, job.expiresAt(), job.errorCode()
        );
    }
}