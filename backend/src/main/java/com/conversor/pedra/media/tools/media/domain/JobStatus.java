package com.conversor.pedra.media.tools.media.domain;

public enum JobStatus {
    QUEUED, DOWNLOADING, CONVERTING, READY, FAILED, EXPIRED;

    public boolean isTerminal() {
        return this == READY || this == FAILED || this == EXPIRED;
    }
}