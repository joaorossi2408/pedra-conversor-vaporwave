package com.conversor.pedra.media.tools.media.infra.extractor;

import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class YouTubeUrlValidator {

    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "music.youtube.com",
            "youtu.be"
    );

    private static final Pattern VIDEO_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{11}$");

    public String extractVideoId(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > 500) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }

        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }

        if (uri.getRawUserInfo() != null || uri.getPort() != -1) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }

        String host = uri.getHost();
        if (host == null || !ALLOWED_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }

        String candidateId = parseVideoIdFromUri(host.toLowerCase(Locale.ROOT), uri);
        return validateVideoId(candidateId);
    }

    public String validateVideoId(String videoId) {
        if (videoId == null || !VIDEO_ID_PATTERN.matcher(videoId).matches()) {
            throw new BusinessException(ErrorCode.INVALID_URL);
        }
        return videoId;
    }

    public String buildCanonicalUrl(String videoId) {
        String safeId = validateVideoId(videoId);
        return "https://www.youtube.com/watch?v=" + safeId;
    }

    private String parseVideoIdFromUri(String normalizedHost, URI uri) {
        String path = uri.getPath() != null ? uri.getPath() : "";

        if ("youtu.be".equals(normalizedHost)) {
            return extractSingleSegment(path);
        }

        if ("/watch".equals(path)) {
            return extractQueryParam(uri.getRawQuery(), "v");
        }

        if (path.startsWith("/shorts/")) {
            return extractSingleSegment(path.substring("/shorts".length()));
        }

        if (path.startsWith("/embed/")) {
            return extractSingleSegment(path.substring("/embed".length()));
        }

        return null;
    }

    private String extractSingleSegment(String path) {
        String trimmed = path.startsWith("/") ? path.substring(1) : path;
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty() || trimmed.contains("/")) {
            return null;
        }
        return trimmed;
    }

    private String extractQueryParam(String rawQuery, String paramName) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
            if (paramName.equals(key)) {
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}