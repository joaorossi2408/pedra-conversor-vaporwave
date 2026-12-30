package com.conversor.pedra.media.newsletter.api;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubscribeRequest(
        @NotBlank(message = "Informe um e-mail.")
        @Email(message = "Informe um e-mail valido.")
        @Size(max = 254, message = "E-mail excede o tamanho maximo.")
        String email,

        @AssertTrue(message = "E necessario aceitar o recebimento de novidades por e-mail.")
        boolean consent,

        String turnstileToken
) {}