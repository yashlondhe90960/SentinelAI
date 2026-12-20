package com.sentinel.diagnosis.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "diagnosis_recommendations")
public class DiagnosisRecommendation {

    @Id
    private UUID id;

    @Column(name = "diagnosis_id", nullable = false)
    private UUID diagnosisId;

    @Column(name = "priority_order", nullable = false)
    private int priorityOrder;

    @Column(name = "step_text", nullable = false)
    private String stepText;

    protected DiagnosisRecommendation() {}

    public DiagnosisRecommendation(UUID id, UUID diagnosisId, int priorityOrder, String stepText) {
        this.id = id;
        this.diagnosisId = diagnosisId;
        this.priorityOrder = priorityOrder;
        this.stepText = stepText;
    }

    public UUID getId() { return id; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public int getPriorityOrder() { return priorityOrder; }
    public String getStepText() { return stepText; }
}
