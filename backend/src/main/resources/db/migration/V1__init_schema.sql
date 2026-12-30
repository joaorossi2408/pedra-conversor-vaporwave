CREATE TABLE newsletter_subscribers (
    id                UUID PRIMARY KEY,
    email             VARCHAR(254) NOT NULL UNIQUE,
    status            VARCHAR(20)  NOT NULL,
    unsubscribe_token UUID         NOT NULL UNIQUE,
    consent_ip_hash   CHAR(64)     NOT NULL,
    subscribed_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    unsubscribed_at   TIMESTAMPTZ
);

CREATE INDEX idx_newsletter_subscribers_status
    ON newsletter_subscribers (status);

CREATE TABLE media_job_metrics (
    id                UUID PRIMARY KEY,
    format            VARCHAR(10) NOT NULL,
    quality           VARCHAR(10) NOT NULL,
    duration_seconds  INTEGER,
    file_size_bytes   BIGINT,
    processing_ms     BIGINT,
    final_status      VARCHAR(20) NOT NULL,
    error_code        VARCHAR(50),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_media_job_metrics_created_at
    ON media_job_metrics (created_at);