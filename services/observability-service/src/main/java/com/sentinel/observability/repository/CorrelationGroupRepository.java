package com.sentinel.observability.repository;

import com.sentinel.observability.domain.CorrelationGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CorrelationGroupRepository extends JpaRepository<CorrelationGroup, UUID> {
    List<CorrelationGroup> findTop50ByOrderByCreatedAtDesc();
}
