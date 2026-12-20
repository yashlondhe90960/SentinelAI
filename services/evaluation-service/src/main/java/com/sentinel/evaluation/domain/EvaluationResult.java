package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluation_results")
public class EvaluationResult {

    @Id
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "case_id")
    private UUID caseId;

    @Column(name = "diagnosis_id")
    private UUID diagnosisId;

    @Column(name = "scenario_code", length = 32)
    private String scenarioCode;

    @Column(name = "repetition_index", nullable = false)
    private int repetitionIndex;

    @Column(name = "schema_valid", nullable = false)
    private boolean schemaValid;

    @Column(name = "root_cause_accuracy")
    private Double rootCauseAccuracy;

    @Column(name = "evidence_grounding_score", nullable = false)
    private double evidenceGroundingScore;

    @Column(name = "hallucination_count", nullable = false)
    private int hallucinationCount;

    @Column(name = "affected_services_f1")
    private Double affectedServicesF1;

    @Column(name = "completeness_score", nullable = false)
    private double completenessScore;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    @Column(name = "estimated_cost_usd", precision = 12, scale = 6)
    private BigDecimal estimatedCostUsd;

    @Column(name = "judge_relevance")
    private Double judgeRelevance;

    @Column(name = "judge_reasoning")
    private Double judgeReasoning;

    @Column(name = "judge_recommendation_quality")
    private Double judgeRecommendationQuality;

    @Column(name = "judge_clarity")
    private Double judgeClarity;

    @Column(name = "judge_confidence")
    private Double judgeConfidence;

    @Column(name = "judge_details_json")
    private String judgeDetailsJson;

    @Column(name = "deterministic_details_json")
    private String deterministicDetailsJson;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    protected EvaluationResult() {}

    public EvaluationResult(UUID id, UUID runId, UUID caseId, UUID diagnosisId, String scenarioCode, int repetitionIndex,
                            boolean schemaValid, Double rootCauseAccuracy, double evidenceGroundingScore, int hallucinationCount,
                            Double affectedServicesF1, double completenessScore, long latencyMs, Integer inputTokens,
                            Integer outputTokens, BigDecimal estimatedCostUsd, Double judgeRelevance, Double judgeReasoning,
                            Double judgeRecommendationQuality, Double judgeClarity, Double judgeConfidence,
                            String judgeDetailsJson, String deterministicDetailsJson) {
        this.id = id;
        this.runId = runId;
        this.caseId = caseId;
        this.diagnosisId = diagnosisId;
        this.scenarioCode = scenarioCode;
        this.repetitionIndex = repetitionIndex;
        this.schemaValid = schemaValid;
        this.rootCauseAccuracy = rootCauseAccuracy;
        this.evidenceGroundingScore = evidenceGroundingScore;
        this.hallucinationCount = hallucinationCount;
        this.affectedServicesF1 = affectedServicesF1;
        this.completenessScore = completenessScore;
        this.latencyMs = latencyMs;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.estimatedCostUsd = estimatedCostUsd;
        this.judgeRelevance = judgeRelevance;
        this.judgeReasoning = judgeReasoning;
        this.judgeRecommendationQuality = judgeRecommendationQuality;
        this.judgeClarity = judgeClarity;
        this.judgeConfidence = judgeConfidence;
        this.judgeDetailsJson = judgeDetailsJson;
        this.deterministicDetailsJson = deterministicDetailsJson;
        this.evaluatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getRunId() { return runId; }
    public UUID getCaseId() { return caseId; }
    public UUID getDiagnosisId() { return diagnosisId; }
    public String getScenarioCode() { return scenarioCode; }
    public int getRepetitionIndex() { return repetitionIndex; }
    public boolean isSchemaValid() { return schemaValid; }
    public Double getRootCauseAccuracy() { return rootCauseAccuracy; }
    public double getEvidenceGroundingScore() { return evidenceGroundingScore; }
    public int getHallucinationCount() { return hallucinationCount; }
    public Double getAffectedServicesF1() { return affectedServicesF1; }
    public double getCompletenessScore() { return completenessScore; }
    public long getLatencyMs() { return latencyMs; }
    public Integer getInputTokens() { return inputTokens; }
    public Integer getOutputTokens() { return outputTokens; }
    public BigDecimal getEstimatedCostUsd() { return estimatedCostUsd; }
    public Double getJudgeRelevance() { return judgeRelevance; }
    public Double getJudgeReasoning() { return judgeReasoning; }
    public Double getJudgeRecommendationQuality() { return judgeRecommendationQuality; }
    public Double getJudgeClarity() { return judgeClarity; }
    public Double getJudgeConfidence() { return judgeConfidence; }
    public String getJudgeDetailsJson() { return judgeDetailsJson; }
    public String getDeterministicDetailsJson() { return deterministicDetailsJson; }
    public Instant getEvaluatedAt() { return evaluatedAt; }
}
