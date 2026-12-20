package com.sentinel.observability.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_nodes")
public class ServiceNode {

    @Id
    private UUID id;

    @Column(name = "service_name", nullable = false, unique = true, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "service_type", nullable = false, length = 32)
    private String serviceType;

    @Column(name = "health_status", nullable = false, length = 32)
    private String healthStatus;

    @Column(name = "owner_team", length = 128)
    private String ownerTeam;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ServiceNode() {}

    public ServiceNode(UUID id, String serviceName, String environment, String serviceType, String ownerTeam) {
        this.id = id;
        this.serviceName = serviceName;
        this.environment = environment != null ? environment : "prod";
        this.serviceType = serviceType != null ? serviceType : "SERVICE";
        this.healthStatus = "HEALTHY";
        this.ownerTeam = ownerTeam;
        this.lastSeenAt = Instant.now();
        this.createdAt = this.lastSeenAt;
    }

    public UUID getId() { return id; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getServiceType() { return serviceType; }
    public String getHealthStatus() { return healthStatus; }
    public String getOwnerTeam() { return ownerTeam; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setHealthStatus(String healthStatus) { this.healthStatus = healthStatus; }
    public void touchLastSeen(Instant ts) { this.lastSeenAt = ts != null ? ts : Instant.now(); }
}
