package com.conversor.pedra.media.newsletter.application;

import com.conversor.pedra.media.newsletter.domain.Subscriber;
import com.conversor.pedra.media.newsletter.domain.SubscriberStatus;
import com.conversor.pedra.media.newsletter.infra.EmailGateway;
import com.conversor.pedra.media.newsletter.infra.SubscriberRepository;
import com.conversor.pedra.media.shared.config.NewsletterProperties;
import com.conversor.pedra.media.shared.security.ClientIpResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class NewsletterService {

    private static final Logger log = LoggerFactory.getLogger(NewsletterService.class);

    private final SubscriberRepository repository;
    private final EmailGateway emailGateway;
    private final ClientIpResolver ipResolver;
    private final NewsletterProperties properties;

    public NewsletterService(
            SubscriberRepository repository,
            EmailGateway emailGateway,
            ClientIpResolver ipResolver,
            NewsletterProperties properties
    ) {
        this.repository = repository;
        this.emailGateway = emailGateway;
        this.ipResolver = ipResolver;
        this.properties = properties;
    }

    @Transactional
    public void subscribe(String rawEmail, String clientIp) {
        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        String ipHash = ipResolver.hashIp(clientIp, properties.ipHashSalt());

        Optional<Subscriber> existing = repository.findByEmail(normalizedEmail);
        Subscriber target;

        if (existing.isPresent()) {
            Subscriber current = existing.get();
            if (current.getStatus() == SubscriberStatus.ACTIVE) {
                return;
            }
            current.reactivate(ipHash);
            target = repository.save(current);
        } else {
            target = repository.save(Subscriber.createActive(normalizedEmail, ipHash));
        }

        String unsubscribeUrl = buildUnsubscribeUrl(target.getUnsubscribeToken());
        dispatchWelcomeAsync(target.getEmail(), unsubscribeUrl);
    }

    @Transactional
    public boolean unsubscribe(UUID token) {
        Optional<Subscriber> found = repository.findByUnsubscribeToken(token);
        if (found.isEmpty()) {
            return false;
        }
        Subscriber subscriber = found.get();
        if (subscriber.getStatus() != SubscriberStatus.UNSUBSCRIBED) {
            subscriber.unsubscribe();
            repository.save(subscriber);
        }
        return true;
    }

    private String buildUnsubscribeUrl(UUID token) {
        String base = properties.publicBaseUrl().replaceAll("/+$", "");
        return base + "/api/v1/newsletter/unsubscribe?token=" + token;
    }

    private void dispatchWelcomeAsync(String email, String unsubscribeUrl) {
        Thread.ofVirtual().name("newsletter-mail-", 0).start(() -> {
            try {
                emailGateway.sendWelcomeEmail(email, unsubscribeUrl);
            } catch (RuntimeException ex) {
                log.error("Erro assincrono ao disparar e-mail de boas-vindas", ex);
            }
        });
    }
}