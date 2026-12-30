package com.conversor.pedra.media.tools.media.infra.storage;

import com.conversor.pedra.media.tools.media.domain.MediaJob;
import org.springframework.stereotype.Component;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryJobStore implements JobStore {
    private final ConcurrentHashMap<UUID, MediaJob> jobs = new ConcurrentHashMap<>();

    @Override public void save(MediaJob job) { jobs.put(job.jobId(), job); }
    @Override public Optional<MediaJob> findById(UUID jobId) { return Optional.ofNullable(jobs.get(jobId)); }
    @Override public Collection<MediaJob> findAll() { return List.copyOf(jobs.values()); }
    @Override public void remove(UUID jobId) { jobs.remove(jobId); }
}