package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluation_feedback")
public class EvaluationFeedback {

    @Id
    private UUID id;

    @Column(name = "evaluation_result_id")
    private UUID evaluationResultId;

    @Column(name = "diagnosis_id", nullable = false)
    private UUID diagnosisId;

    @Column(name = "reviewer_user_id")
    private UUID reviewerUserId;

    @Column(name = "diagnosis_accurate", nullable = false)
    private boolean diagnosisAccurate;

    @Column(name = "confirmed_root_cause")
    private String confirmedRootCause;

    @Column(name = "usefulness_rating", nullable = false)
    private int usefulnessRating;

    @Column
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EvaluationFeedback() {}

    public EvaluationFeedback(UUID id, UUID evaluationResultId, UUID diagnosisId, UUID reviewerUserId,
                              boolean diagnosisAccurate, String confirmedRootCause, int usefulnessRating, String notes) {
        this.id = id;
        this.evaluationResultId = evaluationResultId;
        this.diagnosisId = diagnosisId;
        this.reviewerUserId = reviewerUserId;
        this.diagnosisAccurate = diagnosisAccurate;
        this.confirmedRootCause = confirmedRootCause;
        this.usefulnessRating = usefulnessRating;
        this.notes = notes;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getEvaluationResultId() { return evaluationResultId; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public UUID getReviewerUserId() { return reviewerUserId; }
    public boolean isDiagnosisAccurate() { return diagnosisAccurate; }
    public String getConfirmedRootCause() { return confirmedRootCause; }
    public int getUsefulnessRating() { return usefulnessRating; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
}
