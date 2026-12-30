package com.conversor.pedra.media.tools.media.application;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import com.conversor.pedra.media.tools.media.domain.*;
import com.conversor.pedra.media.tools.media.infra.processor.MediaProcessor;
import com.conversor.pedra.media.tools.media.infra.storage.EphemeralFileStorage;
import com.conversor.pedra.media.tools.media.infra.storage.JobStore;
import com.conversor.pedra.media.tools.media.infra.storage.MediaJobMetricRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class MediaJobService {

    private static final Logger log = LoggerFactory.getLogger(MediaJobService.class);
    private static final Duration POST_DOWNLOAD_GRACE_TTL = Duration.ofMinutes(2);

    public record DownloadHandle(Path filePath, String filename, String contentType, long fileSizeBytes) {}

    private final MediaInspectService inspectService;
    private final MediaProcessor mediaProcessor;
    private final EphemeralFileStorage fileStorage;
    private final JobStore jobStore;
    private final JobEventPublisher eventPublisher;
    private final MediaJobMetricRepository metricRepository;
    private final MediaProperties properties;
    private final ExecutorService workerExecutor;

    public MediaJobService(
            MediaInspectService inspectService,
            MediaProcessor mediaProcessor,
            EphemeralFileStorage fileStorage,
            JobStore jobStore,
            JobEventPublisher eventPublisher,
            MediaJobMetricRepository metricRepository,
            MediaProperties properties,
            @Qualifier("mediaWorkerExecutor") ExecutorService workerExecutor
    ) {
        this.inspectService = inspectService;
        this.mediaProcessor = mediaProcessor;
        this.fileStorage = fileStorage;
        this.jobStore = jobStore;
        this.eventPublisher = eventPublisher;
        this.metricRepository = metricRepository;
        this.properties = properties;
        this.workerExecutor = workerExecutor;
    }

    public MediaJob createJob(String videoId, MediaFormat format, MediaQuality quality) {
        fileStorage.ensureDiskSpaceAvailable();
        MediaMetadata metadata = inspectService.inspectByVideoId(videoId);

        UUID jobId = UUID.randomUUID();
        String filename = fileStorage.sanitizeFilename(metadata.title(), format, quality);
        MediaJob job = MediaJob.queued(jobId, metadata.videoId(), format, quality, filename, metadata.durationSeconds());
        jobStore.save(job);

        try {
            workerExecutor.execute(() -> executeJob(jobId));
        } catch (RejectedExecutionException ex) {
            jobStore.remove(jobId);
            log.warn("Fila de conversao lotada. Job rejeitado para videoId={}", videoId);
            throw new BusinessException(ErrorCode.QUEUE_FULL);
        }
        return job;
    }

    public MediaJob getJob(UUID jobId) {
        return jobStore.findById(jobId).orElseThrow(() -> new BusinessException(ErrorCode.JOB_NOT_FOUND));
    }

    public SseEmitter subscribeEvents(UUID jobId) {
        return eventPublisher.subscribe(getJob(jobId));
    }

    public DownloadHandle prepareDownload(UUID jobId) {
        MediaJob job = getJob(jobId);

        if (job.status() == JobStatus.EXPIRED) {
            throw new BusinessException(ErrorCode.JOB_EXPIRED);
        }
        if (job.status() != JobStatus.READY || job.filePath() == null) {
            throw new BusinessException(ErrorCode.JOB_NOT_READY);
        }
        if (job.expiresAt() != null && Instant.now().isAfter(job.expiresAt())) {
            expireJobNow(job);
            throw new BusinessException(ErrorCode.JOB_EXPIRED);
        }

        Path safePath = fileStorage.verifyInsideBaseDir(job.filePath());
        if (!Files.isRegularFile(safePath)) {
            expireJobNow(job);
            throw new BusinessException(ErrorCode.JOB_EXPIRED);
        }

        return new DownloadHandle(
                safePath, job.filename(), job.format().contentType(),
                job.fileSizeBytes() != null ? job.fileSizeBytes() : 0L
        );
    }

    public void shortenTtlAfterDownload(UUID jobId) {
        jobStore.findById(jobId).ifPresent(job -> {
            if (job.status() != JobStatus.READY) {
                return;
            }
            Instant shortened = Instant.now().plus(POST_DOWNLOAD_GRACE_TTL);
            if (job.expiresAt() == null || shortened.isBefore(job.expiresAt())) {
                jobStore.save(job.withExpiresAt(shortened));
            }
        });
    }

    private void executeJob(UUID jobId) {
        MediaJob initial = jobStore.findById(jobId).orElse(null);
        if (initial == null) {
            return;
        }

        Instant startedAt = Instant.now();
        MediaJob running = initial.markDownloading(1);
        jobStore.save(running);
        eventPublisher.publish(running);

        var lastStatus = new AtomicReference<>(JobStatus.DOWNLOADING);
        var lastPercent = new AtomicInteger(1);

        try {
            Path jobDir = fileStorage.createJobDirectory(jobId);

            mediaProcessor.process(initial.videoId(), initial.format(), initial.quality(), jobDir, (status, progress) -> {
                boolean statusChanged = status != lastStatus.get();
                boolean significantStep = (progress - lastPercent.get()) >= 3;
                if (!statusChanged && !significantStep) {
                    return;
                }
                lastStatus.set(status);
                lastPercent.set(progress);

                jobStore.findById(jobId).ifPresent(current -> {
                    MediaJob updated = (status == JobStatus.CONVERTING)
                            ? current.markConverting(progress)
                            : current.markDownloading(progress);
                    jobStore.save(updated);
                    eventPublisher.publish(updated);
                });
            });

            Path outputFile = fileStorage.findOutputFile(jobId, initial.format())
                    .orElseThrow(() -> new BusinessException(ErrorCode.MEDIA_UNAVAILABLE));

            long sizeBytes = Files.size(outputFile);
            Instant expiresAt = Instant.now().plus(Duration.ofMinutes(properties.fileTtlMinutes()));

            MediaJob ready = jobStore.findById(jobId).orElse(running).markReady(outputFile, sizeBytes, expiresAt);
            jobStore.save(ready);
            eventPublisher.publish(ready);
            recordMetric(ready, startedAt, null);

            log.info("Job {} concluido: {} ({} bytes)", jobId, ready.filename(), sizeBytes);
        } catch (BusinessException ex) {
            failJob(jobId, startedAt, ex.getErrorCode().name());
        } catch (IOException | RuntimeException ex) {
            log.error("Erro inesperado no processamento do job {}", jobId, ex);
            failJob(jobId, startedAt, ErrorCode.INTERNAL_ERROR.name());
        }
    }

    private void failJob(UUID jobId, Instant startedAt, String errorCode) {
        fileStorage.deleteJobDirectory(jobId);
        jobStore.findById(jobId).ifPresent(current -> {
            MediaJob failed = current.markFailed(errorCode);
            jobStore.save(failed);
            eventPublisher.publish(failed);
            recordMetric(failed, startedAt, errorCode);
        });
    }

    private void expireJobNow(MediaJob job) {
        fileStorage.deleteJobDirectory(job.jobId());
        MediaJob expired = job.markExpired();
        jobStore.save(expired);
        eventPublisher.publish(expired);
    }

    private void recordMetric(MediaJob job, Instant startedAt, String errorCode) {
        try {
            long processingMs = Duration.between(startedAt, Instant.now()).toMillis();
            metricRepository.save(new MediaJobMetric(
                    job.jobId(), job.format(), job.quality(), job.durationSeconds(),
                    job.fileSizeBytes(), processingMs, job.status(), errorCode, Instant.now()
            ));
        } catch (RuntimeException ex) {
            log.warn("Falha ao registrar metrica do job {}: {}", job.jobId(), ex.getMessage());
        }
    }
}