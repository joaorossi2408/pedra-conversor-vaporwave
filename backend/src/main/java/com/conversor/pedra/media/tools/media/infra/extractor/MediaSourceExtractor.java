package com.conversor.pedra.media.tools.media.infra.extractor;

import com.conversor.pedra.media.tools.media.domain.MediaMetadata;

public interface MediaSourceExtractor {

    MediaMetadata inspect(String videoId);
}