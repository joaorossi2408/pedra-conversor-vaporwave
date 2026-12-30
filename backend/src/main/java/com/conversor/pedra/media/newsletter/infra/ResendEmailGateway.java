package com.conversor.pedra.media.newsletter.infra;

import com.conversor.pedra.media.shared.config.NewsletterProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "pedra.newsletter.provider", havingValue = "resend")
public class ResendEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailGateway.class);

    private final RestClient restClient;
    private final NewsletterProperties properties;

    public ResendEmailGateway(NewsletterProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.resend.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.resendApiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public void sendWelcomeEmail(String toEmail, String unsubscribeUrl) {
        Map<String, Object> payload = Map.of(
                "from", properties.fromName() + " <" + properties.fromEmail() + ">",
                "to", List.of(toEmail),
                "subject", EmailTemplateFactory.welcomeSubject(),
                "text", EmailTemplateFactory.welcomePlainText(unsubscribeUrl),
                "html", EmailTemplateFactory.welcomeHtml(unsubscribeUrl)
        );

        try {
            restClient.post()
                    .uri("/emails")
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("E-mail de boas-vindas enviado via Resend API.");
        } catch (RuntimeException ex) {
            log.error("Falha ao enviar e-mail via Resend API", ex);
        }
    }
}