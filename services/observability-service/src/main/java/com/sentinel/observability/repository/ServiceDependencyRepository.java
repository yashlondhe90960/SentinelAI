package com.sentinel.observability.repository;

import com.sentinel.observability.domain.ServiceDependency;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ServiceDependencyRepository extends JpaRepository<ServiceDependency, UUID> {
    List<ServiceDependency> findBySourceService_ServiceNameOrTargetService_ServiceName(String source, String target);
    boolean existsBySourceService_IdAndTargetService_IdAndDependencyType(UUID sourceId, UUID targetId, String type);
}
