package com.conversor.pedra.media.tools.media.infra.storage;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.shared.error.BusinessException;
import com.conversor.pedra.media.shared.error.ErrorCode;
import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@Component
public class EphemeralFileStorage {

    private static final Logger log = LoggerFactory.getLogger(EphemeralFileStorage.class);
    private static final int MAX_BASE_FILENAME_LENGTH = 80;

    private final Path baseDir;
    private final long minFreeDiskBytes;

    public EphemeralFileStorage(MediaProperties properties) {
        this.baseDir = properties.workDirPath();
        this.minFreeDiskBytes = properties.minFreeDiskMb() * 1024L * 1024L;
        ensureBaseDirExists();
    }

    public void ensureDiskSpaceAvailable() {
        ensureBaseDirExists();
        try {
            long usable = Files.getFileStore(baseDir).getUsableSpace();
            if (usable < minFreeDiskBytes) {
                log.warn("Espaco em disco insuficiente em {}: {} MB livres", baseDir, usable / (1024 * 1024));
                throw new BusinessException(ErrorCode.QUEUE_FULL);
            }
        } catch (IOException ex) {
            log.error("Falha ao verificar espaco livre em disco", ex);
            throw new BusinessException(ErrorCode.QUEUE_FULL);
        }
    }

    public Path createJobDirectory(UUID jobId) {
        ensureBaseDirExists();
        Path jobDir = resolveSafeJobDir(jobId);
        try {
            return Files.createDirectories(jobDir);
        } catch (IOException ex) {
            log.error("Falha ao criar diretorio temporario para jobId={}", jobId, ex);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    public Optional<Path> findOutputFile(UUID jobId, MediaFormat format) {
        Path jobDir = resolveSafeJobDir(jobId);
        if (!Files.isDirectory(jobDir)) {
            return Optional.empty();
        }
        String expectedExt = "." + format.extension();
        try (Stream<Path> files = Files.list(jobDir)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(expectedExt))
                    .map(this::verifyInsideBaseDir)
                    .findFirst();
        } catch (IOException ex) {
            log.error("Falha ao localizar arquivo de saida para jobId={}", jobId, ex);
            return Optional.empty();
        }
    }

    public Path verifyInsideBaseDir(Path candidate) {
        Path normalized = candidate.toAbsolutePath().normalize();
        if (!normalized.startsWith(baseDir)) {
            throw new SecurityException("Acesso fora do diretorio efemero bloqueado: " + normalized);
        }
        return normalized;
    }

    public void deleteJobDirectory(UUID jobId) {
        deleteRecursively(resolveSafeJobDir(jobId));
    }

    public void cleanAllOrphansOnStartup() {
        if (!Files.isDirectory(baseDir)) {
            return;
        }
        try (Stream<Path> entries = Files.list(baseDir)) {
            entries.forEach(this::deleteRecursively);
            log.info("Diretorio efemero {} limpo na inicializacao.", baseDir);
        } catch (IOException ex) {
            log.warn("Nao foi possivel limpar sobras em {}", baseDir, ex);
        }
    }

    public String sanitizeFilename(String rawTitle, MediaFormat format, MediaQuality quality) {
        String normalized = rawTitle == null ? "" : Normalizer.normalize(rawTitle, Normalizer.Form.NFD);
        String withoutAccents = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        String safe = withoutAccents
                .replaceAll("[^a-zA-Z0-9_-]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-+|-+$", "")
                .toLowerCase(Locale.ROOT);

        if (safe.length() > MAX_BASE_FILENAME_LENGTH) {
            safe = safe.substring(0, MAX_BASE_FILENAME_LENGTH).replaceAll("-+$", "");
        }
        if (safe.isBlank()) {
            safe = "media";
        }

        String qualityTag = (format == MediaFormat.MP3)
                ? quality.audioBitrate()
                : quality.maxVideoHeight() + "p";

        return safe + "-" + qualityTag + "." + format.extension();
    }

    private Path resolveSafeJobDir(UUID jobId) {
        return verifyInsideBaseDir(baseDir.resolve(jobId.toString()));
    }

    private void ensureBaseDirExists() {
        try {
            Files.createDirectories(baseDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Nao foi possivel criar work-dir: " + baseDir, ex);
        }
    }

    private void deleteRecursively(Path target) {
        Path safeTarget = verifyInsideBaseDir(target);
        if (!Files.exists(safeTarget)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(safeTarget)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ex) {
                    log.warn("Falha ao remover arquivo temporario {}", path, ex);
                }
            });
        } catch (IOException ex) {
            log.warn("Falha ao percorrer diretorio temporario {}", safeTarget, ex);
        }
    }
}