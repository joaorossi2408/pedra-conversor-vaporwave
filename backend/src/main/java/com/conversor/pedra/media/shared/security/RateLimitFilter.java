package com.conversor.pedra.media.shared.security;

import com.conversor.pedra.media.shared.config.SecurityProperties;
import com.conversor.pedra.media.shared.error.ErrorCode;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long STALE_ENTRY_TTL_MS = Duration.ofHours(2).toMillis();

    private record Rule(String name, int capacity, Duration window) {}
    private record BucketEntry(Bucket bucket, long lastAccessMs) {}

    private final Map<String, Rule> postRules;
    private final int maxTrackedIps;
    private final ClientIpResolver ipResolver;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, BucketEntry> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(
            SecurityProperties securityProperties,
            ClientIpResolver ipResolver,
            ObjectMapper objectMapper
    ) {
        SecurityProperties.RateLimit limits = securityProperties.rateLimit();
        this.postRules = Map.of(
                "/api/v1/tools/media/inspect",
                new Rule("inspect", limits.inspectPerMinute(), Duration.ofMinutes(1)),
                "/api/v1/tools/media/jobs",
                new Rule("jobs", limits.jobsPerTenMinutes(), Duration.ofMinutes(10)),
                "/api/v1/newsletter/subscribe",
                new Rule("subscribe", limits.subscribePerHour(), Duration.ofHours(1))
        );
        this.maxTrackedIps = limits.maxTrackedIps();
        this.ipResolver = ipResolver;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = normalizePath(request.getRequestURI());
        Rule rule = postRules.get(path);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = ipResolver.resolveIp(request);
        String key = rule.name() + ":" + clientIp;
        long now = System.currentTimeMillis();

        if (!buckets.containsKey(key) && buckets.size() >= maxTrackedIps) {
            evictStaleBuckets();
            if (buckets.size() >= maxTrackedIps) {
                writeRateLimitResponse(response, 60);
                return;
            }
        }

        BucketEntry entry = buckets.compute(key, (ignored, existing) -> {
            if (existing == null) {
                return new BucketEntry(createBucket(rule), now);
            }
            return new BucketEntry(existing.bucket(), now);
        });

        ConsumptionProbe probe = entry.bucket().tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long retryAfterSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        writeRateLimitResponse(response, retryAfterSeconds);
    }

    @Scheduled(fixedDelay = 600_000)
    public void evictStaleBuckets() {
        long cutoff = System.currentTimeMillis() - STALE_ENTRY_TTL_MS;
        buckets.entrySet().removeIf(entry -> entry.getValue().lastAccessMs() < cutoff);
    }

    private Bucket createBucket(Rule rule) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(rule.capacity())
                .refillGreedy(rule.capacity(), rule.window())
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String normalizePath(String uri) {
        if (uri == null || uri.isBlank()) {
            return "";
        }
        if (uri.length() > 1 && uri.endsWith("/")) {
            return uri.substring(0, uri.length() - 1);
        }
        return uri;
    }

    private void writeRateLimitResponse(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        ErrorCode code = ErrorCode.RATE_LIMIT_EXCEEDED;
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));

        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("detail", code.defaultMessage());
        problem.put("status", code.status().value());
        problem.put("title", code.name());
        problem.put("code", code.name());
        problem.put("retryAfterSeconds", retryAfterSeconds);
        problem.put("timestamp", Instant.now().toString());

        response.getWriter().write(objectMapper.writeValueAsString(problem));
        response.getWriter().flush();
    }
}