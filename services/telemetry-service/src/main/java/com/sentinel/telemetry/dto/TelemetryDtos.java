package com.sentinel.telemetry.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TelemetryDtos {
    private TelemetryDtos() {}

    public record LogIngestRequest(
            UUID eventId,
            @NotNull Instant timestamp,
            @NotBlank @Size(max = 128) String serviceName,
            @NotBlank @Size(max = 64) String environment,
            @NotBlank @Pattern(regexp = "DEBUG|INFO|WARN|ERROR|FATAL") String logLevel,
            @NotBlank String message,
            String traceId,
            String spanId,
            String correlationId,
            Map<String, Object> metadata
    ) {}

    public record MetricIngestRequest(
            UUID eventId,
            @NotNull Instant timestamp,
            @NotBlank @Size(max = 128) String serviceName,
            @NotBlank @Size(max = 64) String environment,
            @NotBlank @Size(max = 128) String metricName,
            @NotNull Double metricValue,
            String unit,
            String correlationId,
            Map<String, Object> tags
    ) {}

    public record TraceIngestRequest(
            UUID eventId,
            @NotBlank String traceId,
            @NotBlank String spanId,
            String parentSpanId,
            @NotBlank @Size(max = 128) String serviceName,
            @NotBlank @Size(max = 64) String environment,
            @NotBlank String operationName,
            @NotNull Instant startTime,
            @NotNull @Min(0) Long durationMs,
            @NotBlank @Pattern(regexp = "OK|ERROR|TIMEOUT") String status,
            String correlationId
    ) {}

    public record DeploymentIngestRequest(
            @NotBlank @Size(max = 128) String serviceName,
            @NotBlank @Size(max = 64) String environment,
            @NotBlank @Size(max = 128) String version,
            String deployedBy,
            Map<String, Object> metadata,
            Instant deployedAt
    ) {}

    public record BatchLogRequest(@NotEmpty @Size(max = 500) List<@Valid LogIngestRequest> items) {}
    public record BatchMetricRequest(@NotEmpty @Size(max = 500) List<@Valid MetricIngestRequest> items) {}
    public record BatchTraceRequest(@NotEmpty @Size(max = 500) List<@Valid TraceIngestRequest> items) {}

    public record IngestResponse(UUID id, UUID eventId, boolean duplicate) {}
    public record BatchIngestResponse(int accepted, int duplicates) {}
}
