package com.sentinel.contracts.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AnomalyCorrelatedPayload(
        UUID correlationGroupId,
        UUID primaryAnomalyId,
        String candidateRootService,
        String environment,
        List<UUID> anomalyIds,
        List<String> affectedServices,
        double correlationScore,
        String correlationRationale,
        Instant windowStart,
        Instant windowEnd
) {}
