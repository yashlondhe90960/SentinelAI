package com.sentinel.diagnosis.repository;

import com.sentinel.diagnosis.domain.PromptVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface PromptVersionRepository extends JpaRepository<PromptVersion, UUID> {
    Optional<PromptVersion> findFirstByRoleTypeAndActiveTrueOrderByCreatedAtDesc(String roleType);
    Optional<PromptVersion> findByPromptKeyAndVersion(String promptKey, String version);
    Optional<PromptVersion> findFirstByRoleTypeAndVersion(String roleType, String version);
}
