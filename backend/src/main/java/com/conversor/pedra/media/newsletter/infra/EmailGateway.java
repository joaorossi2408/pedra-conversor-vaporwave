package com.conversor.pedra.media.newsletter.infra;

public interface EmailGateway {
    void sendWelcomeEmail(String toEmail, String unsubscribeUrl);
}