package com.conversor.pedra.media.newsletter.api;

import com.conversor.pedra.media.newsletter.application.NewsletterService;
import com.conversor.pedra.media.shared.security.ClientIpResolver;
import com.conversor.pedra.media.shared.security.TurnstileVerifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/newsletter")
public class NewsletterController {

    private static final String GENERIC_ACCEPT_MESSAGE =
            "Inscricao recebida! Se o e-mail informado for valido, voce recebera uma confirmacao em instantes.";

    private final NewsletterService newsletterService;
    private final TurnstileVerifier turnstileVerifier;
    private final ClientIpResolver ipResolver;

    public NewsletterController(
            NewsletterService newsletterService,
            TurnstileVerifier turnstileVerifier,
            ClientIpResolver ipResolver
    ) {
        this.newsletterService = newsletterService;
        this.turnstileVerifier = turnstileVerifier;
        this.ipResolver = ipResolver;
    }

    @PostMapping("/subscribe")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubscribeResponse subscribe(@Valid @RequestBody SubscribeRequest request, HttpServletRequest httpRequest) {
        String clientIp = ipResolver.resolveIp(httpRequest);
        turnstileVerifier.verify(request.turnstileToken(), clientIp);
        newsletterService.subscribe(request.email(), clientIp);
        return new SubscribeResponse(GENERIC_ACCEPT_MESSAGE);
    }

    @GetMapping(path = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribe(@RequestParam UUID token) {
        boolean removed = newsletterService.unsubscribe(token);
        String body = removed
                ? "<!DOCTYPE html><html lang=\"pt-BR\"><body style=\"font-family:Arial,sans-serif;padding:40px;background:#0f172a;color:#e2e8f0;\"><h2>Inscricao cancelada</h2><p>Seu e-mail foi removido da newsletter do Pedra Media.</p></body></html>"
                : "<!DOCTYPE html><html lang=\"pt-BR\"><body style=\"font-family:Arial,sans-serif;padding:40px;background:#0f172a;color:#e2e8f0;\"><h2>Link invalido ou expirado</h2><p>Nao encontramos uma inscricao ativa para este link.</p></body></html>";

        HttpStatus status = removed ? HttpStatus.OK : HttpStatus.NOT_FOUND;
        return ResponseEntity.status(status)
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "no-store")
                .body(body);
    }
}