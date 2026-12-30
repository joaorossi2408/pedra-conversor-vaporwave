package com.conversor.pedra.media.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    private static final String API_CSP = "default-src 'none'; frame-ancestors 'none'";
    private static final String UNSUBSCRIBE_CSP = "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");

        String uri = request.getRequestURI() != null ? request.getRequestURI() : "";
        String csp = uri.endsWith("/api/v1/newsletter/unsubscribe") ? UNSUBSCRIBE_CSP : API_CSP;
        response.setHeader("Content-Security-Policy", csp);

        filterChain.doFilter(request, response);
    }
}