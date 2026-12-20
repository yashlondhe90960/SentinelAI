package com.sentinel.evaluation.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class EvaluationDtos {
    private EvaluationDtos() {}

    public record DiagnosisCandidate(
            UUID diagnosisId,
            String status,
            String summary,
            String severity,
            List<HypothesisCandidate> rootCauseHypotheses,
            List<String> affectedServices,
            List<String> recommendedInvestigations,
            List<String> missingEvidence,
            List<String> limitations,
            String modelName,
            String promptVersion,
            Integer inputTokens,
            Integer outputTokens,
            Long latencyMs
    ) {
        public record HypothesisCandidate(String cause, double confidence, List<String> evidence) {}
    }

    public record GroundTruthContext(
            String expectedRootCause,
            List<String> rootCauseAliases,
            List<String> expectedEvidence,
            List<String> expectedAffectedServices,
            List<String> acceptableRecommendations
    ) {}

    public record DeterministicScores(
            boolean schemaValid,
            Double rootCauseAccuracy,
            double evidenceGroundingScore,
            int hallucinationCount,
            Double affectedServicesF1,
            double completenessScore,
            boolean latencyWithinLimit,
            boolean tokensWithinLimit,
            BigDecimal estimatedCostUsd,
            List<String> issues
    ) {}

    public record JudgeOutputDto(
            double relevance,
            double reasoning,
            double recommendationQuality,
            double clarity,
            double unsupportedAssertionsPenalty,
            double evaluationConfidence,
            String explanation,
            List<String> supportingObservations,
            List<String> identifiedIssues
    ) {}

    public record TriggerOfflineRunRequest(
            @NotNull UUID datasetId,
            @NotBlank String targetModel,
            @NotBlank String diagnosisPromptVersion,
            Double temperature,
            Boolean toolsEnabled,
            @Min(1) @Max(5) Integer repetitions,
            Boolean enableLlmJudge
    ) {}

    public record CreateDatasetRequest(
            @NotBlank String name,
            @NotBlank String version,
            String description,
            String createdBy
    ) {}

    public record CreateCaseRequest(
            @NotBlank String scenarioCode,
            @NotBlank String title,
            @NotBlank String description,
            @NotBlank String primaryService,
            @NotBlank String inputTelemetryJson,
            @NotBlank String serviceTopologyJson,
            @NotBlank String expectedRootCause,
            @NotNull List<String> rootCauseAliases,
            @NotNull List<String> expectedEvidence,
            @NotNull List<String> expectedAffectedServices,
            @NotNull List<String> acceptableRecommendations
    ) {}

    public record FeedbackRequest(
            UUID evaluationResultId,
            @NotNull UUID diagnosisId,
            UUID reviewerUserId,
            @NotNull Boolean diagnosisAccurate,
            String confirmedRootCause,
            @Min(1) @Max(5) int usefulnessRating,
            String notes
    ) {}

    public record UpdatePricingRequest(
            @NotBlank String modelName,
            @NotNull BigDecimal inputPricePer1mTokens,
            @NotNull BigDecimal outputPricePer1mTokens
    ) {}

    public record RunComparisonDto(
            UUID runAId,
            UUID runBId,
            String modelA,
            String modelB,
            String promptA,
            String promptB,
            Map<String, Double> metricsA,
            Map<String, Double> metricsB,
            Map<String, Double> deltasBMinusA
    ) {}
}
