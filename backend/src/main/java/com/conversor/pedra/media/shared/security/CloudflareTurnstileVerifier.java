package com.conversor.pedra.media.shared.security;

import com.conversor.pedra.media.shared.config.SecurityProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Component
public class CloudflareTurnstileVerifier implements TurnstileVerifier {

    private static final Logger log = LoggerFactory.getLogger(CloudflareTurnstileVerifier.class);

    private final SecurityProperties.Turnstile config;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public CloudflareTurnstileVerifier(SecurityProperties securityProperties, ObjectMapper objectMapper) {
        this.config = securityProperties.turnstile();
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @Override
    public void verify(String token, String remoteIp) {
        if (!config.enabled()) {
            return;
        }
        if (config.secretKey() == null || config.secretKey().isBlank()) {
            log.error("Turnstile habilitado sem secret-key configurada.");
            throw new BusinessException(ErrorCode.CAPTCHA_FAILED);
        }
        if (token == null || token.isBlank() || token.length() > 2048) {
            throw new BusinessException(ErrorCode.CAPTCHA_FAILED);
        }

        var form = new LinkedMultiValueMap<String, String>();
        form.add("secret", config.secretKey());
        form.add("response", token);
        if (remoteIp != null && !remoteIp.isBlank() && !"unknown".equals(remoteIp)) {
            form.add("remoteip", remoteIp);
        }

        try {
            String rawResponse = restClient.post()
                    .uri(config.verifyUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(String.class);

            if (rawResponse == null || rawResponse.isBlank()) {
                throw new BusinessException(ErrorCode.CAPTCHA_FAILED);
            }

            JsonNode root = objectMapper.readTree(rawResponse);
            if (!root.path("success").asBoolean(false)) {
                log.warn("Token Turnstile rejeitado pela Cloudflare: {}", root.path("error-codes"));
                throw new BusinessException(ErrorCode.CAPTCHA_FAILED);
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("Falha ao validar token Turnstile (fail-closed).", ex);
            throw new BusinessException(ErrorCode.CAPTCHA_FAILED);
        }
    }
}