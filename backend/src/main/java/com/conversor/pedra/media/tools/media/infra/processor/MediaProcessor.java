package com.conversor.pedra.media.tools.media.infra.processor;

import com.conversor.pedra.media.tools.media.domain.JobStatus;
import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;
import java.nio.file.Path;

public interface MediaProcessor {
    @FunctionalInterface
    interface ProgressListener {
        void onProgress(JobStatus status, int progressPercent);
    }

    void process(String videoId, MediaFormat format, MediaQuality quality, Path jobDir, ProgressListener listener);
}