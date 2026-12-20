package com.sentinel.observability.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TopologyDtos {
    private TopologyDtos() {}

    public record RegisterServiceRequest(
            @NotBlank String serviceName,
            String environment,
            String serviceType,
            String ownerTeam
    ) {}

    public record CreateDependencyRequest(
            @NotBlank String sourceService,
            @NotBlank String targetService,
            String dependencyType
    ) {}

    public record ServiceNodeDto(
            UUID id,
            String serviceName,
            String environment,
            String serviceType,
            String healthStatus,
            String ownerTeam,
            Instant lastSeenAt
    ) {}

    public record DependencyEdgeDto(
            UUID id,
            String sourceService,
            String targetService,
            String dependencyType,
            String status
    ) {}

    public record TopologyGraphDto(
            List<ServiceNodeDto> nodes,
            List<DependencyEdgeDto> edges
    ) {}
}
