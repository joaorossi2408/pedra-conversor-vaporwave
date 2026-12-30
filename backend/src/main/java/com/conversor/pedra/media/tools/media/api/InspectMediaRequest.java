package com.conversor.pedra.media.tools.media.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InspectMediaRequest(
        @NotBlank(message = "Informe a URL do video.")
        @Size(max = 500, message = "A URL excede o tamanho maximo permitido.")
        String url
) {}