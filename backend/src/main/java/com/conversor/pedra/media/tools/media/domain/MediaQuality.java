package com.conversor.pedra.media.tools.media.domain;

public enum MediaQuality {
    LOW("128k", 480),
    MEDIUM("192k", 720),
    HIGH("320k", 1080);

    private final String audioBitrate;
    private final int maxVideoHeight;

    MediaQuality(String audioBitrate, int maxVideoHeight) {
        this.audioBitrate = audioBitrate;
        this.maxVideoHeight = maxVideoHeight;
    }

    public String audioBitrate() {
        return audioBitrate;
    }

    public int maxVideoHeight() {
        return maxVideoHeight;
    }
}