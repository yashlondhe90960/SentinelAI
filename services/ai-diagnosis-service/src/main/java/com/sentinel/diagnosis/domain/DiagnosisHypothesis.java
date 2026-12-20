package com.sentinel.diagnosis.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "diagnosis_hypotheses")
public class DiagnosisHypothesis {

    @Id
    private UUID id;

    @Column(name = "diagnosis_id", nullable = false)
    private UUID diagnosisId;

    @Column(name = "rank_order", nullable = false)
    private int rankOrder;

    @Column(nullable = false)
    private String cause;

    @Column(nullable = false)
    private double confidence;

    @Column(name = "evidence_refs_json", nullable = false)
    private String evidenceRefsJson;

    protected DiagnosisHypothesis() {}

    public DiagnosisHypothesis(UUID id, UUID diagnosisId, int rankOrder, String cause, double confidence, String evidenceRefsJson) {
        this.id = id;
        this.diagnosisId = diagnosisId;
        this.rankOrder = rankOrder;
        this.cause = cause;
        this.confidence = confidence;
        this.evidenceRefsJson = evidenceRefsJson;
    }

    public UUID getId() { return id; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public int getRankOrder() { return rankOrder; }
    public String getCause() { return cause; }
    public double getConfidence() { return confidence; }
    public String getEvidenceRefsJson() { return evidenceRefsJson; }
}
