package com.sentinel.auth.config;

import com.sentinel.auth.domain.Role;
import com.sentinel.auth.domain.User;
import com.sentinel.auth.repository.RoleRepository;
import com.sentinel.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;
import java.util.UUID;

@Configuration
public class DevUserSeeder {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    @Bean
    ApplicationRunner seedDefaultUsers(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            @Value("${sentinel.seed.enabled:true}") boolean seedEnabled
    ) {
        return args -> {
            if (!seedEnabled) {
                return;
            }
            seedIfMissing(userRepository, roleRepository, passwordEncoder, "admin@sentinel.local", "Admin123!", "Sentinel Admin", "ADMIN");
            seedIfMissing(userRepository, roleRepository, passwordEncoder, "engineer@sentinel.local", "Engineer123!", "Sentinel SRE", "ENGINEER");
            seedIfMissing(userRepository, roleRepository, passwordEncoder, "viewer@sentinel.local", "Viewer123!", "Sentinel Viewer", "VIEWER");
        };
    }

    private void seedIfMissing(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            String email,
            String rawPassword,
            String fullName,
            String roleName
    ) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = new User(UUID.randomUUID(), email, passwordEncoder.encode(rawPassword), fullName, Set.of(role));
        userRepository.save(user);
        log.info("Seeded default dev user {} with role {}", email, roleName);
    }
}
