package com.sentinel.diagnosis.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DiagnosisDtos {
    private DiagnosisDtos() {}

    public record RootCauseHypothesisDto(
            @NotBlank String cause,
            @DecimalMin("0.0") @DecimalMax("1.0") double confidence,
            @NotNull List<String> evidence
    ) {}

    public record DiagnosisOutputDto(
            @NotBlank String summary,
            @NotEmpty List<@Valid RootCauseHypothesisDto> rootCauseHypotheses,
            @NotNull List<String> affectedServices,
            @NotEmpty List<String> recommendedInvestigations,
            @NotNull List<String> missingEvidence,
            @NotNull List<String> limitations,
            @NotBlank @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL") String severity
    ) {}

    public record ScenarioDiagnosisRequest(
            @NotBlank String primaryService,
            String environment,
            String rationale,
            List<String> affectedServices,
            Map<String, Object> telemetryContext,
            String modelName,
            String promptVersion,
            Double temperature,
            Boolean toolsEnabled,
            Boolean publishEvent
    ) {}

    public record CreatePromptRequest(
            @NotBlank String promptKey,
            @NotBlank String version,
            @NotBlank @Pattern(regexp = "SYSTEM|DIAGNOSIS") String roleType,
            @NotBlank String templateText,
            String modelDefaultsJson,
            String createdBy
    ) {}

    public record DiagnosisDetailResponse(
            UUID diagnosisId,
            UUID anomalyId,
            UUID correlationGroupId,
            String primaryService,
            String status,
            String summary,
            String severity,
            List<RootCauseHypothesisDto> rootCauseHypotheses,
            List<String> affectedServices,
            List<String> recommendedInvestigations,
            List<String> missingEvidence,
            List<String> limitations,
            String modelName,
            String promptVersion,
            Double temperature,
            Integer inputTokens,
            Integer outputTokens,
            Long latencyMs,
            String confidenceDisclaimer,
            Instant createdAt
    ) {}
}
