package com.sentinel.diagnosis.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "diagnoses")
public class Diagnosis {

    @Id
    private UUID id;

    @Column(name = "anomaly_id")
    private UUID anomalyId;

    @Column(name = "correlation_group_id")
    private UUID correlationGroupId;

    @Column(name = "model_execution_id")
    private UUID modelExecutionId;

    @Column(name = "primary_service", nullable = false, length = 128)
    private String primaryService;

    @Column(nullable = false)
    private String summary;

    @Column(nullable = false, length = 32)
    private String severity;

    @Column(name = "affected_services_json", nullable = false)
    private String affectedServicesJson;

    @Column(name = "missing_evidence_json", nullable = false)
    private String missingEvidenceJson;

    @Column(name = "limitations_json", nullable = false)
    private String limitationsJson;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Diagnosis() {}

    public Diagnosis(UUID id, UUID anomalyId, UUID correlationGroupId, UUID modelExecutionId, String primaryService,
                     String summary, String severity, String affectedServicesJson, String missingEvidenceJson,
                     String limitationsJson, String status) {
        this.id = id;
        this.anomalyId = anomalyId;
        this.correlationGroupId = correlationGroupId;
        this.modelExecutionId = modelExecutionId;
        this.primaryService = primaryService;
        this.summary = summary;
        this.severity = severity;
        this.affectedServicesJson = affectedServicesJson;
        this.missingEvidenceJson = missingEvidenceJson;
        this.limitationsJson = limitationsJson;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getAnomalyId() { return anomalyId; }
    public UUID getCorrelationGroupId() { return correlationGroupId; }
    public UUID getModelExecutionId() { return modelExecutionId; }
    public String getPrimaryService() { return primaryService; }
    public String getSummary() { return summary; }
    public String getSeverity() { return severity; }
    public String getAffectedServicesJson() { return affectedServicesJson; }
    public String getMissingEvidenceJson() { return missingEvidenceJson; }
    public String getLimitationsJson() { return limitationsJson; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
