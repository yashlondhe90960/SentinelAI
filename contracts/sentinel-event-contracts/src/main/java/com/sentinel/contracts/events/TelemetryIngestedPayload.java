package com.sentinel.contracts.events;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record TelemetryIngestedPayload(
        UUID telemetryId,
        String telemetryType,
        String serviceName,
        String environment,
        Instant eventTimestamp,
        String traceId,
        String spanId,
        String parentSpanId,
        String logLevel,
        String message,
        String metricName,
        Double metricValue,
        String unit,
        String operationName,
        Long durationMs,
        String status,
        Map<String, Object> attributes
) {}
