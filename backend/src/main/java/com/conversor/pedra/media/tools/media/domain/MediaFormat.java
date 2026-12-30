package com.conversor.pedra.media.tools.media.domain;

public enum MediaFormat {
    MP3("audio/mpeg", "mp3"),
    MP4("video/mp4", "mp4");

    private final String contentType;
    private final String extension;

    MediaFormat(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }
}