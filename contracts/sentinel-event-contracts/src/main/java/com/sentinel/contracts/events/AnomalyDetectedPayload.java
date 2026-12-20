package com.sentinel.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record AnomalyDetectedPayload(
        UUID anomalyId,
        String serviceName,
        String environment,
        String anomalyType,
        String metricName,
        Double observedValue,
        Double baselineValue,
        String severity,
        String traceId,
        Instant detectedAt
) {}
