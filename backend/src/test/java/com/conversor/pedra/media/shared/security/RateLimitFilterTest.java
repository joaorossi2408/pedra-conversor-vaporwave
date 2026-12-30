package com.conversor.pedra.media.shared.security;

import com.conversor.pedra.media.shared.config.SecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitFilterTest {

    private RateLimitFilter createFilter(int inspectLimit, int jobsLimit, int subscribeLimit) {
        var props = new SecurityProperties(
                false,
                new SecurityProperties.Turnstile(false, "", "https://challenges.cloudflare.com/turnstile/v0/siteverify"),
                new SecurityProperties.RateLimit(inspectLimit, jobsLimit, subscribeLimit, 1000)
        );
        return new RateLimitFilter(props, new ClientIpResolver(false), new ObjectMapper());
    }

    @Test
    void deveBloquearCom429ERetryAfterAoExcederLimite() throws Exception {
        RateLimitFilter filter = createFilter(15, 2, 3);

        for (int i = 0; i < 2; i++) {
            var req = new MockHttpServletRequest("POST", "/api/v1/tools/media/jobs");
            req.setRemoteAddr("10.0.0.1");
            var res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertEquals(200, res.getStatus());
        }

        var blockedReq = new MockHttpServletRequest("POST", "/api/v1/tools/media/jobs");
        blockedReq.setRemoteAddr("10.0.0.1");
        var blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());

        assertEquals(429, blockedRes.getStatus());
        assertEquals("application/problem+json;charset=UTF-8", blockedRes.getContentType());
        assertNotNull(blockedRes.getHeader("Retry-After"));
        assertTrue(blockedRes.getContentAsString().contains("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void naoDeveLimitarPreflightOptionsOuRotasGet() throws Exception {
        RateLimitFilter filter = createFilter(1, 1, 1);

        var optionsReq = new MockHttpServletRequest("OPTIONS", "/api/v1/tools/media/jobs");
        optionsReq.setRemoteAddr("10.0.0.2");
        var optionsRes = new MockHttpServletResponse();
        filter.doFilter(optionsReq, optionsRes, new MockFilterChain());
        assertEquals(200, optionsRes.getStatus());

        for (int i = 0; i < 5; i++) {
            var getReq = new MockHttpServletRequest("GET", "/api/v1/tools/media/jobs/123");
            getReq.setRemoteAddr("10.0.0.2");
            var getRes = new MockHttpServletResponse();
            filter.doFilter(getReq, getRes, new MockFilterChain());
            assertEquals(200, getRes.getStatus());
        }
    }
}