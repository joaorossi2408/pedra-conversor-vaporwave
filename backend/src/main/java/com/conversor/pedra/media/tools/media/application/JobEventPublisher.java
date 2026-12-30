package com.conversor.pedra.media.tools.media.application;

import com.conversor.pedra.media.tools.media.api.JobStatusResponse;
import com.conversor.pedra.media.tools.media.domain.MediaJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class JobEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(JobEventPublisher.class);
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(6).toMillis();

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(MediaJob currentSnapshot) {
        UUID jobId = currentSnapshot.jobId();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        if (currentSnapshot.status().isTerminal()) {
            sendAndComplete(emitter, currentSnapshot);
            return emitter;
        }

        var list = emitters.computeIfAbsent(jobId, ignored -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable cleanup = () -> removeEmitter(jobId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ignored -> cleanup.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("job-status")
                    .data(JobStatusResponse.from(currentSnapshot), MediaType.APPLICATION_JSON));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    public void publish(MediaJob job) {
        var list = emitters.get(job.jobId());
        if (list == null || list.isEmpty()) {
            return;
        }

        JobStatusResponse payload = JobStatusResponse.from(job);
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name("job-status")
                        .data(payload, MediaType.APPLICATION_JSON));
                if (job.status().isTerminal()) {
                    emitter.complete();
                }
            } catch (IOException ex) {
                log.debug("Cliente SSE desconectado para jobId={}", job.jobId());
                removeEmitter(job.jobId(), emitter);
            }
        }

        if (job.status().isTerminal()) {
            emitters.remove(job.jobId());
        }
    }

    private void sendAndComplete(SseEmitter emitter, MediaJob job) {
        try {
            emitter.send(SseEmitter.event()
                    .name("job-status")
                    .data(JobStatusResponse.from(job), MediaType.APPLICATION_JSON));
            emitter.complete();
        } catch (IOException ex) {
            emitter.completeWithError(ex);
        }
    }

    private void removeEmitter(UUID jobId, SseEmitter emitter) {
        var list = emitters.get(jobId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(jobId, list);
            }
        }
    }
}