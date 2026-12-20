package com.sentinel.contracts.events;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DiagnosisCompletedPayload(
        UUID diagnosisId,
        UUID anomalyId,
        UUID correlationGroupId,
        String primaryService,
        String status,
        String modelName,
        String promptVersion,
        Double temperature,
        Long latencyMs,
        Integer inputTokens,
        Integer outputTokens,
        Map<String, Object> suppliedTelemetrySnapshot,
        String summary,
        List<HypothesisItem> rootCauseHypotheses,
        List<String> affectedServices,
        List<String> recommendedInvestigations,
        List<String> missingEvidence,
        List<String> limitations,
        String severity
) {
    public record HypothesisItem(
            String cause,
            double confidence,
            List<String> evidence
    ) {}
}
