package com.conversor.pedra.media.tools.media.infra.storage;

import com.conversor.pedra.media.tools.media.domain.MediaJob;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface JobStore {
    void save(MediaJob job);
    Optional<MediaJob> findById(UUID jobId);
    Collection<MediaJob> findAll();
    void remove(UUID jobId);
}