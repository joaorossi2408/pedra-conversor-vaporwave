package com.conversor.pedra.media.tools.media.domain;

public record MediaMetadata(
        String videoId,
        String title,
        String author,
        int durationSeconds,
        String thumbnailUrl,
        boolean live
) {}