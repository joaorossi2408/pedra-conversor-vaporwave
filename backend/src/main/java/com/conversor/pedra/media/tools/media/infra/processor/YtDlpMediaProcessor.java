package com.conversor.pedra.media.tools.media.infra.processor;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import com.conversor.pedra.media.tools.media.domain.JobStatus;
import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;
import com.conversor.pedra.media.tools.media.infra.extractor.YouTubeUrlValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class YtDlpMediaProcessor implements MediaProcessor {

    private static final Logger log = LoggerFactory.getLogger(YtDlpMediaProcessor.class);
    private static final Pattern PROGRESS_PATTERN = Pattern.compile("PEDRA_PROGRESS:\\s*([0-9]+(?:\\.[0-9]+)?)%");
    private static final int MAX_LOG_TAIL_LINES = 25;

    private final MediaProperties properties;
    private final YouTubeUrlValidator urlValidator;

    public YtDlpMediaProcessor(MediaProperties properties, YouTubeUrlValidator urlValidator) {
        this.properties = properties;
        this.urlValidator = urlValidator;
    }

    @Override
    public void process(String videoId, MediaFormat format, MediaQuality quality, Path jobDir, ProgressListener listener) {
        String canonicalUrl = urlValidator.buildCanonicalUrl(videoId);
        List<String> command = buildCommand(canonicalUrl, format, quality, jobDir);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(jobDir.toFile());
        pb.redirectErrorStream(true);

        Process process;
        try {
            process = pb.start();
        } catch (IOException ex) {
            log.error("Falha ao iniciar processo yt-dlp para conversao de videoId={}", videoId, ex);
            throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Processador de midia indisponivel no servidor.");
        }

        Deque<String> outputTail = new ArrayDeque<>(MAX_LOG_TAIL_LINES);
        AtomicInteger highestProgress = new AtomicInteger(0);

        Thread outputReader = Thread.ofVirtual().start(() -> {
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    appendTail(outputTail, line);
                    handleOutputLine(line, highestProgress, listener);
                }
            } catch (IOException ex) {
                log.debug("Stream de leitura encerrado para videoId={}: {}", videoId, ex.getMessage());
            }
        });

        try {
            boolean finished = process.waitFor(properties.conversionTimeoutSeconds(), TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                outputReader.join(1000);
                log.warn("Timeout na conversao de videoId={} ({}/{})", videoId, format, quality);
                throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Tempo limite excedido durante a conversao.");
            }
            outputReader.join(2000);
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.EXTRACTOR_ERROR, "Conversao interrompida.");
        }

        if (process.exitValue() != 0) {
            String tailText = String.join("\n", outputTail);
            log.warn("yt-dlp falhou na conversao (exit={}) para videoId={}:\n{}", process.exitValue(), videoId, tailText);
            throw mapFailure(tailText);
        }
    }

    private List<String> buildCommand(String canonicalUrl, MediaFormat format, MediaQuality quality, Path jobDir) {
        String outputTemplate = jobDir.resolve("output.%(ext)s").toString();

        List<String> cmd = new ArrayList<>();
        cmd.add(properties.ytDlpBinary());
        cmd.add("--no-playlist");
        cmd.add("--no-warnings");
        cmd.add("--no-exec");
        cmd.add("--newline");
        cmd.add("--use-extractors");
        cmd.add("youtube");
        cmd.add("--socket-timeout");
        cmd.add("15");
        cmd.add("--max-filesize");
        cmd.add(properties.maxFileSizeMb() + "M");
        cmd.add("--progress-template");
        cmd.add("download:PEDRA_PROGRESS:%(progress._percent_str)s");

        if (!"ffmpeg".equalsIgnoreCase(properties.ffmpegBinary().trim())) {
            cmd.add("--ffmpeg-location");
            cmd.add(properties.ffmpegBinary());
        }

        if (format == MediaFormat.MP3) {
            cmd.add("-f");
            cmd.add("bestaudio/best");
            cmd.add("-x");
            cmd.add("--audio-format");
            cmd.add("mp3");
            cmd.add("--audio-quality");
            cmd.add(quality.audioBitrate().toUpperCase(Locale.ROOT));
        } else {
            int maxH = quality.maxVideoHeight();
            String selector = String.format(
                    "bestvideo[height<=%d][vcodec^=avc1]+bestaudio[ext=m4a]"
                            + "/bestvideo[height<=%d][ext=mp4]+bestaudio[ext=m4a]"
                            + "/best[height<=%d][ext=mp4]/best[height<=%d]",
                    maxH, maxH, maxH, maxH
            );
            cmd.add("-f");
            cmd.add(selector);
            cmd.add("--merge-output-format");
            cmd.add("mp4");
        }

        cmd.add("-o");
        cmd.add(outputTemplate);
        cmd.add("--");
        cmd.add(canonicalUrl);
        return cmd;
    }

    private void handleOutputLine(String line, AtomicInteger highestProgress, ProgressListener listener) {
        Matcher matcher = PROGRESS_PATTERN.matcher(line);
        if (matcher.find()) {
            double raw = Double.parseDouble(matcher.group(1));
            int mapped = Math.min(85, Math.max(1, (int) Math.round(raw * 0.85)));
            int prev = highestProgress.get();
            if (mapped > prev && highestProgress.compareAndSet(prev, mapped)) {
                listener.onProgress(JobStatus.DOWNLOADING, mapped);
            }
            return;
        }

        if (line.contains("[ExtractAudio]") || line.contains("[Merger]") || line.contains("[Fixup")) {
            int prev = highestProgress.get();
            if (prev < 90 && highestProgress.compareAndSet(prev, 90)) {
                listener.onProgress(JobStatus.CONVERTING, 90);
            }
        }
    }

    private void appendTail(Deque<String> tail, String line) {
        if (tail.size() == MAX_LOG_TAIL_LINES) {
            tail.removeFirst();
        }
        tail.addLast(line);
    }

    private BusinessException mapFailure(String output) {
        String lower = output.toLowerCase(Locale.ROOT);
        if (lower.contains("file is larger than max-filesize")
                || lower.contains("private video")
                || lower.contains("video unavailable")
                || lower.contains("members-only")
                || lower.contains("age-restricted")) {
            return new BusinessException(ErrorCode.MEDIA_UNAVAILABLE);
        }
        return new BusinessException(ErrorCode.EXTRACTOR_ERROR);
    }
}