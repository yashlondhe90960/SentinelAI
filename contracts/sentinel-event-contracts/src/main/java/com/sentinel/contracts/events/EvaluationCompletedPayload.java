package com.sentinel.contracts.events;

import java.util.UUID;

public record EvaluationCompletedPayload(
        UUID evaluationResultId,
        UUID runId,
        String runMode,
        UUID diagnosisId,
        boolean schemaValid,
        Double evidenceGroundingScore,
        int hallucinationCount,
        Double rootCauseAccuracy,
        Double completenessScore,
        Double judgeOverallScore,
        boolean regressionDetected
) {}
