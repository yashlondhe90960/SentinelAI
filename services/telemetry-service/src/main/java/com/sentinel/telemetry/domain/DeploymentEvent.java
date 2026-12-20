package com.sentinel.telemetry.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deployment_events")
public class DeploymentEvent {

    @Id
    private UUID id;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(nullable = false, length = 128)
    private String version;

    @Column(name = "deployed_by", length = 128)
    private String deployedBy;

    @Column(name = "metadata_json")
    private String metadataJson;

    @Column(name = "deployed_at", nullable = false)
    private Instant deployedAt;

    protected DeploymentEvent() {}

    public DeploymentEvent(UUID id, String serviceName, String environment, String version, String deployedBy, String metadataJson, Instant deployedAt) {
        this.id = id;
        this.serviceName = serviceName;
        this.environment = environment;
        this.version = version;
        this.deployedBy = deployedBy;
        this.metadataJson = metadataJson;
        this.deployedAt = deployedAt;
    }

    public UUID getId() { return id; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getVersion() { return version; }
    public String getDeployedBy() { return deployedBy; }
    public String getMetadataJson() { return metadataJson; }
    public Instant getDeployedAt() { return deployedAt; }
}
