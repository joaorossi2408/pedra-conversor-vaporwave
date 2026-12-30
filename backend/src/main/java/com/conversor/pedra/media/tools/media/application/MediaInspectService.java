package com.conversor.pedra.media.tools.media.application;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import com.conversor.pedra.media.tools.media.domain.MediaMetadata;
import com.conversor.pedra.media.tools.media.infra.extractor.MediaSourceExtractor;
import com.conversor.pedra.media.tools.media.infra.extractor.YouTubeUrlValidator;
import org.springframework.stereotype.Service;

@Service
public class MediaInspectService {

    private final YouTubeUrlValidator urlValidator;
    private final MediaSourceExtractor extractor;
    private final MediaProperties properties;

    public MediaInspectService(
            YouTubeUrlValidator urlValidator,
            MediaSourceExtractor extractor,
            MediaProperties properties
    ) {
        this.urlValidator = urlValidator;
        this.extractor = extractor;
        this.properties = properties;
    }

    public MediaMetadata inspectByUrl(String rawUrl) {
        String videoId = urlValidator.extractVideoId(rawUrl);
        return inspectByVideoId(videoId);
    }

    public MediaMetadata inspectByVideoId(String videoId) {
        String safeId = urlValidator.validateVideoId(videoId);
        MediaMetadata metadata = extractor.inspect(safeId);

        if (metadata.live()) {
            throw new BusinessException(ErrorCode.LIVE_STREAM_NOT_ALLOWED);
        }

        if (metadata.durationSeconds() <= 0 || metadata.durationSeconds() > properties.maxDurationSeconds()) {
            throw new BusinessException(ErrorCode.VIDEO_TOO_LONG);
        }

        return metadata;
    }
}