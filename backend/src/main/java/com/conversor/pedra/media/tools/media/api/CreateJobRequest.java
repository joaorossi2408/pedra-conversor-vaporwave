package com.conversor.pedra.media.tools.media.api;

import com.conversor.pedra.media.tools.media.domain.MediaFormat;
import com.conversor.pedra.media.tools.media.domain.MediaQuality;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateJobRequest(
        @NotBlank(message = "Informe o videoId.")
        @Size(min = 11, max = 11, message = "videoId invalido.")
        String videoId,
        @NotNull(message = "Informe o formato desejado (MP3 ou MP4).")
        MediaFormat format,
        @NotNull(message = "Informe a qualidade desejada (LOW, MEDIUM ou HIGH).")
        MediaQuality quality,
        String turnstileToken
) {}