package com.conversor.pedra.media.shared.security;

import com.conversor.pedra.media.shared.config.SecurityProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class TurnstileVerifierTest {

    @Test
    void devePermitirBypassQuandoDesabilitadoEmDev() {
        var props = new SecurityProperties(
                false,
                new SecurityProperties.Turnstile(false, "", "https://challenges.cloudflare.com/turnstile/v0/siteverify"),
                new SecurityProperties.RateLimit(15, 3, 3, 1000)
        );
        var verifier = new CloudflareTurnstileVerifier(props, new ObjectMapper());

        assertDoesNotThrow(() -> verifier.verify(null, "127.0.0.1"));
    }

    @Test
    void deveFalharFechadoSemTokenOuSemSecretQuandoHabilitado() {
        var withSecret = new SecurityProperties(
                true,
                new SecurityProperties.Turnstile(true, "secret-test", "https://challenges.cloudflare.com/turnstile/v0/siteverify"),
                new SecurityProperties.RateLimit(15, 3, 3, 1000)
        );
        var verifier = new CloudflareTurnstileVerifier(withSecret, new ObjectMapper());

        var exBlank = assertThrows(BusinessException.class, () -> verifier.verify("   ", "203.0.113.10"));
        assertEquals(ErrorCode.CAPTCHA_FAILED, exBlank.getErrorCode());

        var withoutSecret = new SecurityProperties(
                true,
                new SecurityProperties.Turnstile(true, "", "https://challenges.cloudflare.com/turnstile/v0/siteverify"),
                new SecurityProperties.RateLimit(15, 3, 3, 1000)
        );
        var verifierNoSecret = new CloudflareTurnstileVerifier(withoutSecret, new ObjectMapper());

        var exNoSecret = assertThrows(BusinessException.class, () -> verifierNoSecret.verify("token-valido", "203.0.113.10"));
        assertEquals(ErrorCode.CAPTCHA_FAILED, exNoSecret.getErrorCode());
    }
}