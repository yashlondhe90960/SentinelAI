package com.sentinel.observability.repository;

import com.sentinel.observability.domain.ServiceNode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ServiceNodeRepository extends JpaRepository<ServiceNode, UUID> {
    Optional<ServiceNode> findByServiceName(String serviceName);
}
