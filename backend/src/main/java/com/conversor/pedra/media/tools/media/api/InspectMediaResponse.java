package com.conversor.pedra.media.tools.media.api;

import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaMetadata;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;

import java.util.List;
import java.util.Map;

public record InspectMediaResponse(
        String videoId,
        String title,
        String author,
        int durationSeconds,
        String thumbnailUrl,
        Map<MediaFormat, List<MediaQuality>> options
) {
    private static final List<MediaQuality> ALL_QUALITIES = List.of(
            MediaQuality.LOW,
            MediaQuality.MEDIUM,
            MediaQuality.HIGH
    );

    public static InspectMediaResponse from(MediaMetadata metadata) {
        return new InspectMediaResponse(
                metadata.videoId(),
                metadata.title(),
                metadata.author(),
                metadata.durationSeconds(),
                metadata.thumbnailUrl(),
                Map.of(
                        MediaFormat.MP3, ALL_QUALITIES,
                        MediaFormat.MP4, ALL_QUALITIES
                )
        );
    }
}