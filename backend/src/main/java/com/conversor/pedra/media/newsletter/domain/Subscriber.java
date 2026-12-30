package com.conversor.pedra.media.newsletter.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "newsletter_subscribers")
public class Subscriber {

    @Id
    private UUID id;

    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubscriberStatus status;

    @Column(name = "unsubscribe_token", nullable = false, unique = true)
    private UUID unsubscribeToken;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "consent_ip_hash", nullable = false, length = 64)
    private String consentIpHash;

    @Column(name = "subscribed_at", nullable = false)
    private Instant subscribedAt;

    @Column(name = "unsubscribed_at")
    private Instant unsubscribedAt;

    protected Subscriber() {}

    public static Subscriber createActive(String normalizedEmail, String consentIpHash) {
        Subscriber s = new Subscriber();
        s.id = UUID.randomUUID();
        s.email = normalizedEmail;
        s.status = SubscriberStatus.ACTIVE;
        s.unsubscribeToken = UUID.randomUUID();
        s.consentIpHash = consentIpHash;
        s.subscribedAt = Instant.now();
        s.unsubscribedAt = null;
        return s;
    }

    public void reactivate(String newConsentIpHash) {
        this.status = SubscriberStatus.ACTIVE;
        this.unsubscribeToken = UUID.randomUUID();
        this.consentIpHash = newConsentIpHash;
        this.subscribedAt = Instant.now();
        this.unsubscribedAt = null;
    }

    public void unsubscribe() {
        this.status = SubscriberStatus.UNSUBSCRIBED;
        this.unsubscribedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public SubscriberStatus getStatus() { return status; }
    public UUID getUnsubscribeToken() { return unsubscribeToken; }
    public String getConsentIpHash() { return consentIpHash; }
    public Instant getSubscribedAt() { return subscribedAt; }
    public Instant getUnsubscribedAt() { return unsubscribedAt; }
}