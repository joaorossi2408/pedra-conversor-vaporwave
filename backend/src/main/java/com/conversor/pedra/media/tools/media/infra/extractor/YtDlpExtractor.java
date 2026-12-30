package com.conversor.pedra.media.tools.media.infra.extractor;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import com.conversor.pedra.media.tools.media.domain.MediaMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class YtDlpExtractor implements MediaSourceExtractor {

    private static final Logger log = LoggerFactory.getLogger(YtDlpExtractor.class);

    private final MediaProperties properties;
    private final YouTubeUrlValidator urlValidator;
    private final ObjectMapper objectMapper;

    public YtDlpExtractor(
            MediaProperties properties,
            YouTubeUrlValidator urlValidator,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.urlValidator = urlValidator;
        this.objectMapper = objectMapper;
    }

    @Override
    public MediaMetadata inspect(String videoId) {
        String canonicalUrl = urlValidator.buildCanonicalUrl(videoId);

        List<String> command = List.of(
                properties.ytDlpBinary(),
                "--dump-single-json",
                "--skip-download",
                "--no-playlist",
                "--no-warnings",
                "--no-exec",
                "--use-extractors", "youtube",
                "--socket-timeout", "15",
                "--",
                canonicalUrl
        );

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false);

        Process process;
        try {
            process = pb.start();
        } catch (IOException ex) {
            log.error("Falha ao iniciar processo yt-dlp", ex);
            throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Extrator de midia indisponivel no servidor.");
        }

        var stdoutRef = new AtomicReference<>("");
        var stderrRef = new AtomicReference<>("");

        Thread stdoutReader = Thread.ofVirtual().start(() -> stdoutRef.set(readAll(process.getInputStream())));
        Thread stderrReader = Thread.ofVirtual().start(() -> stderrRef.set(readAll(process.getErrorStream())));

        try {
            boolean finished = process.waitFor(properties.inspectTimeoutSeconds(), TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                stdoutReader.join(1000);
                stderrReader.join(1000);
                log.warn("Timeout ao inspecionar videoId={}", videoId);
                throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Tempo limite excedido ao consultar o video.");
            }
            stdoutReader.join();
            stderrReader.join();
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Consulta interrompida.");
        }

        if (process.exitValue() != 0) {
            String stderr = stderrRef.get();
            log.warn("yt-dlp falhou no inspect (exit={}) para videoId={}: {}", process.exitValue(), videoId, stderr);
            throw mapExtractorFailure(stderr);
        }

        return parseMetadata(videoId, stdoutRef.get());
    }

    private MediaMetadata parseMetadata(String videoId, String rawJson) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);

            String title = root.path("title").asString("Video sem titulo");
            String author = root.path("uploader").asString(root.path("channel").asString("Desconhecido"));
            int durationSeconds = (int) Math.round(root.path("duration").asDouble(-1));
            String thumbnailUrl = root.path("thumbnail").asString(
                    "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg"
            );

            boolean isLiveFlag = root.path("is_live").asBoolean(false);
            String liveStatus = root.path("live_status").asString("");
            boolean isLive = isLiveFlag
                    || "is_live".equalsIgnoreCase(liveStatus)
                    || "is_upcoming".equalsIgnoreCase(liveStatus);

            return new MediaMetadata(videoId, title, author, durationSeconds, thumbnailUrl, isLive);
        } catch (RuntimeException ex) {
            log.error("Falha ao interpretar JSON de metadados do yt-dlp para videoId={}", videoId, ex);
            throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Nao foi possivel ler os metadados do video.");
        }
    }

    private BusinessException mapExtractorFailure(String stderr) {
        String lower = stderr.toLowerCase(Locale.ROOT);
        if (lower.contains("private video")
                || lower.contains("video unavailable")
                || lower.contains("members-only")
                || lower.contains("age-restricted")) {
            return new BusinessException(ErrorCode.MEDIA_UNAVAILABLE);
        }
        return new BusinessException(ErrorCode.EXTRACTOR_ERROR);
    }

    private String readAll(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "";
        }
    }
}