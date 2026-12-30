package com.conversor.pedra.media.tools.media.infra.extractor;

import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class YouTubeUrlValidatorTest {

    private final YouTubeUrlValidator validator = new YouTubeUrlValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/watch?v=dQw4w9WgXcQ&t=42s&list=PL12345",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?si=abc123",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ",
            "https://www.youtube.com/embed/dQw4w9WgXcQ"
    })
    void deveAceitarUrlsValidasDoYouTube(String url) {
        String id = validator.extractVideoId(url);
        assertEquals("dQw4w9WgXcQ", id);
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", validator.buildCanonicalUrl(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://169.254.169.254/latest/meta-data/",
            "http://localhost:8080/actuator/health",
            "https://www.youtube.com@evil.com/watch?v=dQw4w9WgXcQ",
            "https://evil-youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com:8443/watch?v=dQw4w9WgXcQ",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ;rm -rf /",
            "https://www.youtube.com/watch?v=$(whoami)123",
            "https://www.youtube.com/watch?v=curto",
            "https://youtu.be/dQw4w9WgXcQ/extra"
    })
    void deveRejeitarUrlsMaliciosasOuForaDaAllowlist(String maliciousUrl) {
        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> validator.extractVideoId(maliciousUrl)
        );
        assertEquals(ErrorCode.INVALID_URL, ex.getErrorCode());
    }

    @Test
    void deveRejeitarUrlVaziaOuNula() {
        assertThrows(BusinessException.class, () -> validator.extractVideoId(null));
        assertThrows(BusinessException.class, () -> validator.extractVideoId("   "));
    }
}