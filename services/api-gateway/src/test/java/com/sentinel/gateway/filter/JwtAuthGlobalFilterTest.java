package com.sentinel.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthGlobalFilterTest {

    private static final String SECRET = "sentinel-ai-test-jwt-secret-key-minimum-32-chars!!";
    private final JwtAuthGlobalFilter filter = new JwtAuthGlobalFilter(SECRET, "internal-svc-token");

    @Test
    void shouldAllowPublicLoginRouteWithoutToken() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/api/v1/auth/login").build());
        AtomicBoolean called = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> { called.set(true); return Mono.empty(); };

        filter.filter(exchange, chain).block();
        assertThat(called.get()).isTrue();
    }

    @Test
    void shouldRejectProtectedRouteWithoutToken() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/services").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldForwardIdentityHeadersForValidJwt() {
        String jwt = Jwts.builder()
                .subject("user-123")
                .claim("email", "admin@sentinel.local")
                .claim("roles", List.of("ADMIN"))
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .build()
        );
        AtomicBoolean called = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            called.set(true);
            assertThat(ex.getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("user-123");
            assertThat(ex.getRequest().getHeaders().getFirst("X-User-Roles")).isEqualTo("ADMIN");
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();
        assertThat(called.get()).isTrue();
    }
}
