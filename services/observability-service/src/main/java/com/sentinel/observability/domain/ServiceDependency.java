package com.sentinel.observability.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_dependencies")
public class ServiceDependency {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "source_service_id", nullable = false)
    private ServiceNode sourceService;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "target_service_id", nullable = false)
    private ServiceNode targetService;

    @Column(name = "dependency_type", nullable = false, length = 32)
    private String dependencyType;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ServiceDependency() {}

    public ServiceDependency(UUID id, ServiceNode sourceService, ServiceNode targetService, String dependencyType) {
        this.id = id;
        this.sourceService = sourceService;
        this.targetService = targetService;
        this.dependencyType = dependencyType != null ? dependencyType : "SYNC_HTTP";
        this.status = "ACTIVE";
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public ServiceNode getSourceService() { return sourceService; }
    public ServiceNode getTargetService() { return targetService; }
    public String getDependencyType() { return dependencyType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
