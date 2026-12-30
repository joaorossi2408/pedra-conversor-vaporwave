package com.conversor.pedra.media.newsletter.infra;

import com.conversor.pedra.media.shared.config.NewsletterProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(name = "pedra.newsletter.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailGateway.class);

    private final JavaMailSender mailSender;
    private final NewsletterProperties properties;

    public SmtpEmailGateway(JavaMailSender mailSender, NewsletterProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void sendWelcomeEmail(String toEmail, String unsubscribeUrl) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.fromEmail(), properties.fromName());
            helper.setTo(toEmail);
            helper.setSubject(EmailTemplateFactory.welcomeSubject());
            helper.setText(
                    EmailTemplateFactory.welcomePlainText(unsubscribeUrl),
                    EmailTemplateFactory.welcomeHtml(unsubscribeUrl)
            );
            mailSender.send(message);
            log.info("E-mail de boas-vindas enviado via SMTP (Mailpit) para destino cadastrado.");
        } catch (MessagingException | UnsupportedEncodingException ex) {
            log.error("Falha ao enviar e-mail de boas-vindas via SMTP", ex);
        }
    }
}