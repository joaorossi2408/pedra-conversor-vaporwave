package com.conversor.pedra.media.newsletter.application;

import com.conversor.pedra.media.newsletter.domain.Subscriber;
import com.conversor.pedra.media.newsletter.domain.SubscriberStatus;
import com.conversor.pedra.media.newsletter.infra.EmailGateway;
import com.conversor.pedra.media.newsletter.infra.SubscriberRepository;
import com.conversor.pedra.media.shared.config.NewsletterProperties;
import com.conversor.pedra.media.shared.security.ClientIpResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NewsletterServiceTest {

    @Mock
    private SubscriberRepository repository;

    private final ClientIpResolver ipResolver = new ClientIpResolver(false);
    private final NewsletterProperties props = new NewsletterProperties(
            "smtp", "no-reply@pedra.local", "Pedra Media",
            "http://localhost:8080", "test-salt", ""
    );

    @Test
    void deveCadastrarNovoLeadComEmailNormalizadoIpHasheadoEDispararEmail() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> sentTo = new AtomicReference<>();
        AtomicReference<String> sentLink = new AtomicReference<>();

        EmailGateway gateway = (to, link) -> {
            sentTo.set(to);
            sentLink.set(link);
            latch.countDown();
        };

        when(repository.findByEmail("teste@exemplo.com")).thenReturn(Optional.empty());
        when(repository.save(any(Subscriber.class))).thenAnswer(inv -> inv.getArgument(0));

        NewsletterService service = new NewsletterService(repository, gateway, ipResolver, props);
        service.subscribe("  TESTE@Exemplo.COM ", "127.0.0.1");

        ArgumentCaptor<Subscriber> captor = ArgumentCaptor.forClass(Subscriber.class);
        verify(repository).save(captor.capture());

        Subscriber saved = captor.getValue();
        assertEquals("teste@exemplo.com", saved.getEmail());
        assertEquals(SubscriberStatus.ACTIVE, saved.getStatus());
        assertEquals(64, saved.getConsentIpHash().length());
        assertNotEquals("127.0.0.1", saved.getConsentIpHash());

        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals("teste@exemplo.com", sentTo.get());
        assertTrue(sentLink.get().contains(saved.getUnsubscribeToken().toString()));
    }

    @Test
    void naoDeveReenviarEmailSeLeadJaEstiverAtivo() {
        Subscriber active = Subscriber.createActive("ativo@exemplo.com", "a".repeat(64));
        EmailGateway gateway = mock(EmailGateway.class);

        when(repository.findByEmail("ativo@exemplo.com")).thenReturn(Optional.of(active));

        NewsletterService service = new NewsletterService(repository, gateway, ipResolver, props);
        service.subscribe("ativo@exemplo.com", "127.0.0.1");

        verify(repository, never()).save(any());
        verifyNoInteractions(gateway);
    }

    @Test
    void deveDescadastrarComTokenValido() {
        Subscriber active = Subscriber.createActive("sair@exemplo.com", "b".repeat(64));
        UUID token = active.getUnsubscribeToken();
        EmailGateway gateway = mock(EmailGateway.class);

        when(repository.findByUnsubscribeToken(token)).thenReturn(Optional.of(active));

        NewsletterService service = new NewsletterService(repository, gateway, ipResolver, props);
        assertTrue(service.unsubscribe(token));
        assertEquals(SubscriberStatus.UNSUBSCRIBED, active.getStatus());
        assertNotNull(active.getUnsubscribedAt());
        verify(repository).save(active);
    }
}