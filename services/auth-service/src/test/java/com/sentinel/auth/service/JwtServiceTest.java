package com.sentinel.auth.service;

import com.sentinel.auth.domain.Role;
import com.sentinel.auth.domain.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "sentinel-ai-test-jwt-secret-key-minimum-32-chars!!";

    @Test
    void shouldGenerateAndParseValidAccessToken() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "sre@sentinel.local", "hash", "SRE User", Set.of(new Role("ENGINEER")));

        String token = jwtService.generateAccessToken(user);
        Claims claims = jwtService.parseClaims(token);

        assertThat(claims.getSubject()).isEqualTo(userId.toString());
        assertThat(claims.get("email", String.class)).isEqualTo("sre@sentinel.local");
        assertThat(claims.get("roles", List.class)).containsExactly("ENGINEER");
    }

    @Test
    void shouldRejectTooShortSecret() {
        assertThatThrownBy(() -> new JwtService("short-secret", 60_000))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
