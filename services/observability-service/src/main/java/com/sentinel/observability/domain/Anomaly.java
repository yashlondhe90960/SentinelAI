package com.sentinel.observability.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "anomalies")
public class Anomaly {

    @Id
    private UUID id;

    @Column(name = "service_node_id")
    private UUID serviceNodeId;

    @Column(name = "correlation_group_id")
    private UUID correlationGroupId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "anomaly_type", nullable = false, length = 32)
    private String anomalyType;

    @Column(name = "metric_name", nullable = false, length = 128)
    private String metricName;

    @Column(name = "observed_value", nullable = false)
    private double observedValue;

    @Column(name = "baseline_value")
    private Double baselineValue;

    @Column(nullable = false, length = 32)
    private String severity;

    @Column(name = "lifecycle_status", nullable = false, length = 32)
    private String lifecycleStatus;

    @Column(name = "trace_id", length = 128)
    private String traceId;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "context_json")
    private String contextJson;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Anomaly() {}

    public Anomaly(UUID id, UUID serviceNodeId, String serviceName, String environment, String anomalyType,
                   String metricName, double observedValue, Double baselineValue, String severity,
                   String traceId, String correlationId, String contextJson, Instant detectedAt) {
        this.id = id;
        this.serviceNodeId = serviceNodeId;
        this.serviceName = serviceName;
        this.environment = environment;
        this.anomalyType = anomalyType;
        this.metricName = metricName;
        this.observedValue = observedValue;
        this.baselineValue = baselineValue;
        this.severity = severity;
        this.lifecycleStatus = "DETECTED";
        this.traceId = traceId;
        this.correlationId = correlationId;
        this.contextJson = contextJson;
        this.detectedAt = detectedAt != null ? detectedAt : Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getServiceNodeId() { return serviceNodeId; }
    public UUID getCorrelationGroupId() { return correlationGroupId; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getAnomalyType() { return anomalyType; }
    public String getMetricName() { return metricName; }
    public double getObservedValue() { return observedValue; }
    public Double getBaselineValue() { return baselineValue; }
    public String getSeverity() { return severity; }
    public String getLifecycleStatus() { return lifecycleStatus; }
    public String getTraceId() { return traceId; }
    public String getCorrelationId() { return correlationId; }
    public String getContextJson() { return contextJson; }
    public Instant getDetectedAt() { return detectedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    public void setCorrelationGroupId(UUID correlationGroupId) { this.correlationGroupId = correlationGroupId; }

    public void transitionTo(String newStatus) {
        this.lifecycleStatus = newStatus;
        if ("RESOLVED".equals(newStatus)) {
            this.resolvedAt = Instant.now();
        }
    }
}
