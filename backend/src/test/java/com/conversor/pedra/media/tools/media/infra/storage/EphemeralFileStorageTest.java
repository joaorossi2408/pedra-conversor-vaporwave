package com.conversor.pedra.media.tools.media.infra.storage;

import com.conversor.pedra.media.shared.config.MediaProperties;
import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EphemeralFileStorageTest {

    @TempDir
    Path tempDir;

    private EphemeralFileStorage createStorage() {
        var props = new MediaProperties(
                tempDir.toString(), "yt-dlp", "ffmpeg",
                1800, 700, 2, 8, 30, 300, 10, 256
        );
        return new EphemeralFileStorage(props);
    }

    @Test
    void deveSanitizarAcentosCaracteresEspeciaisECrlf() {
        EphemeralFileStorage storage = createStorage();

        String safeMp3 = storage.sanitizeFilename("Música Épica!! /..\\r\\n\"hack\"", MediaFormat.MP3, MediaQuality.HIGH);
        assertEquals("musica-epica-r-n-hack-320k.mp3", safeMp3);

        String safeMp4 = storage.sanitizeFilename("Aula 01: Álgebra Linear", MediaFormat.MP4, MediaQuality.MEDIUM);
        assertEquals("aula-01-algebra-linear-720p.mp4", safeMp4);

        String fallback = storage.sanitizeFilename("///...!!!", MediaFormat.MP3, MediaQuality.LOW);
        assertEquals("media-128k.mp3", fallback);
    }

    @Test
    void deveBloquearPathTraversalForaDoDiretorioEfemero() {
        EphemeralFileStorage storage = createStorage();
        Path outside = tempDir.resolve("../fora.mp4");

        assertThrows(SecurityException.class, () -> storage.verifyInsideBaseDir(outside));
    }

    @Test
    void deveCriarERemoverDiretorioDoJob() throws Exception {
        EphemeralFileStorage storage = createStorage();
        UUID jobId = UUID.randomUUID();

        Path dir = storage.createJobDirectory(jobId);
        Path dummy = dir.resolve("output.mp3");
        Files.writeString(dummy, "conteudo");
        assertTrue(Files.exists(dummy));

        storage.deleteJobDirectory(jobId);
        assertFalse(Files.exists(dir));
    }
}