package com.conversor.pedra.media.tools.media.application;

import com.conversor.pedra.media.tools.media.domain.JobStatus;
import com.conversor.pedra.media.tools.media.domain.MediaJob;
import com.conversor.pedra.media.tools.media.infra.storage.EphemeralFileStorage;
import com.conversor.pedra.media.tools.media.infra.storage.JobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class JobCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(JobCleanupScheduler.class);
    private static final Duration MEMORY_RETENTION = Duration.ofHours(1);

    private final JobStore jobStore;
    private final EphemeralFileStorage fileStorage;

    public JobCleanupScheduler(JobStore jobStore, EphemeralFileStorage fileStorage) {
        this.jobStore = jobStore;
        this.fileStorage = fileStorage;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void cleanupOnStartup() {
        fileStorage.cleanAllOrphansOnStartup();
    }

    @Scheduled(fixedDelay = 120_000)
    public void cleanupExpiredJobs() {
        Instant now = Instant.now();
        int expiredCount = 0;

        for (MediaJob job : jobStore.findAll()) {
            if (job.status() == JobStatus.READY && job.expiresAt() != null && now.isAfter(job.expiresAt())) {
                fileStorage.deleteJobDirectory(job.jobId());
                jobStore.save(job.markExpired());
                expiredCount++;
            } else if (job.status().isTerminal()
                    && job.completedAt() != null
                    && now.isAfter(job.completedAt().plus(MEMORY_RETENTION))) {
                fileStorage.deleteJobDirectory(job.jobId());
                jobStore.remove(job.jobId());
            }
        }

        if (expiredCount > 0) {
            log.info("Limpeza agendada removeu {} arquivo(s) expirado(s).", expiredCount);
        }
    }
}