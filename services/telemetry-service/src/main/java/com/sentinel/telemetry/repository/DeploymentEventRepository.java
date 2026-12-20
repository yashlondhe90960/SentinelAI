package com.sentinel.telemetry.repository;

import com.sentinel.telemetry.domain.DeploymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DeploymentEventRepository extends JpaRepository<DeploymentEvent, UUID> {
    List<DeploymentEvent> findByServiceNameAndDeployedAtAfterOrderByDeployedAtDesc(String serviceName, Instant since);
}
