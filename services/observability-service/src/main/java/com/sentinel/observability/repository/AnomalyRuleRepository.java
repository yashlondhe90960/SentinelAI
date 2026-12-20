package com.sentinel.observability.repository;

import com.sentinel.observability.domain.AnomalyRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AnomalyRuleRepository extends JpaRepository<AnomalyRule, UUID> {
    List<AnomalyRule> findByEnabledTrue();
}
