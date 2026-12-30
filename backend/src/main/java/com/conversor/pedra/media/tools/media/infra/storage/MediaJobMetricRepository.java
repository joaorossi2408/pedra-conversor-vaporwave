package com.conversor.pedra.media.tools.media.infra.storage;

import com.conversor.pedra.media.tools.media.domain.MediaJobMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface MediaJobMetricRepository extends JpaRepository<MediaJobMetric, UUID> {}