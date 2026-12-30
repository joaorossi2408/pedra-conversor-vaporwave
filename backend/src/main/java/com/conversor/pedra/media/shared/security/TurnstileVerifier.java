package com.conversor.pedra.media.shared.security;

public interface TurnstileVerifier {
    void verify(String token, String remoteIp);
}