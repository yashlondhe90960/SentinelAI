package com.sentinel.auth.service;

import com.sentinel.auth.domain.Role;
import com.sentinel.auth.domain.User;
import com.sentinel.auth.dto.AuthDtos.*;
import com.sentinel.auth.exception.AuthException;
import com.sentinel.auth.repository.AuditLogRepository;
import com.sentinel.auth.repository.RefreshTokenRepository;
import com.sentinel.auth.repository.RoleRepository;
import com.sentinel.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private AuditLogRepository auditLogRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtService jwtService = new JwtService("sentinel-ai-test-jwt-secret-key-minimum-32-chars!!", 60_000);
        authService = new AuthService(
                userRepository, roleRepository, refreshTokenRepository, auditLogRepository,
                passwordEncoder, jwtService, 604_800_000
        );
    }

    @Test
    void shouldRegisterNewUserAndIssueTokens() {
        when(userRepository.existsByEmailIgnoreCase("new@sentinel.local")).thenReturn(false);
        when(roleRepository.findByName("ENGINEER")).thenReturn(Optional.of(new Role("ENGINEER")));

        AuthResponse response = authService.register(new RegisterRequest("new@sentinel.local", "StrongPass1!", "New Eng", "ENGINEER"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().roles()).containsExactly("ENGINEER");
        verify(userRepository).save(any(User.class));
        verify(auditLogRepository).save(any());
    }

    @Test
    void shouldRejectInvalidPasswordOnLogin() {
        User user = new User(UUID.randomUUID(), "sre@sentinel.local", passwordEncoder.encode("Correct1!"), "SRE", Set.of(new Role("ENGINEER")));
        when(userRepository.findByEmailIgnoreCase("sre@sentinel.local")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("sre@sentinel.local", "WrongPass!")))
                .isInstanceOf(AuthException.class);
    }
}
