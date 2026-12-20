package com.sentinel.observability.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "correlation_groups")
public class CorrelationGroup {

    @Id
    private UUID id;

    @Column(name = "correlation_key", nullable = false, length = 128)
    private String correlationKey;

    @Column(name = "candidate_root_service", nullable = false, length = 128)
    private String candidateRootService;

    @Column(name = "affected_services_json", nullable = false)
    private String affectedServicesJson;

    @Column(name = "correlation_score", nullable = false)
    private double correlationScore;

    @Column(nullable = false)
    private String rationale;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "window_end", nullable = false)
    private Instant windowEnd;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CorrelationGroup() {}

    public CorrelationGroup(UUID id, String correlationKey, String candidateRootService, String affectedServicesJson,
                            double correlationScore, String rationale, Instant windowStart, Instant windowEnd) {
        this.id = id;
        this.correlationKey = correlationKey;
        this.candidateRootService = candidateRootService;
        this.affectedServicesJson = affectedServicesJson;
        this.correlationScore = correlationScore;
        this.rationale = rationale;
        this.status = "OPEN";
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getCorrelationKey() { return correlationKey; }
    public String getCandidateRootService() { return candidateRootService; }
    public String getAffectedServicesJson() { return affectedServicesJson; }
    public double getCorrelationScore() { return correlationScore; }
    public String getRationale() { return rationale; }
    public String getStatus() { return status; }
    public Instant getWindowStart() { return windowStart; }
    public Instant getWindowEnd() { return windowEnd; }
    public Instant getCreatedAt() { return createdAt; }

    public void setStatus(String status) { this.status = status; }
    public void updateSummary(String candidateRootService, String affectedServicesJson, double score, String rationale, Instant windowEnd) {
        this.candidateRootService = candidateRootService;
        this.affectedServicesJson = affectedServicesJson;
        this.correlationScore = score;
        this.rationale = rationale;
        this.windowEnd = windowEnd;
    }
}
