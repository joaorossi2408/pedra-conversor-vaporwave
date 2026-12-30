package com.conversor.pedra.media.newsletter.infra;

import com.conversor.pedra.media.newsletter.domain.Subscriber;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SubscriberRepository extends JpaRepository<Subscriber, UUID> {
    Optional<Subscriber> findByEmail(String email);
    Optional<Subscriber> findByUnsubscribeToken(UUID unsubscribeToken);
}