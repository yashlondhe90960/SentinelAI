package com.sentinel.contracts;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sentinel.contracts.events.TelemetryIngestedPayload;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EventEnvelopeTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void shouldSerializeAndDeserializeEventEnvelope() throws Exception {
        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                UUID.randomUUID(),
                "METRIC",
                "payment-service",
                "prod",
                Instant.parse("2026-12-20T07:30:00Z"),
                null,
                null,
                null,
                null,
                null,
                "db.pool.active_ratio",
                0.98,
                "ratio",
                null,
                null,
                null,
                Map.of("pool", "HikariPool-1")
        );

        EventEnvelope<TelemetryIngestedPayload> envelope = EventEnvelope.of(
                SentinelTopics.TELEMETRY_INGESTED,
                "corr-123",
                "telemetry-service",
                payload
        );

        String json = objectMapper.writeValueAsString(envelope);
        EventEnvelope<TelemetryIngestedPayload> restored = objectMapper.readValue(
                json,
                new TypeReference<>() {}
        );

        assertThat(restored.eventId()).isEqualTo(envelope.eventId());
        assertThat(restored.eventType()).isEqualTo(SentinelTopics.TELEMETRY_INGESTED);
        assertThat(restored.eventVersion()).isEqualTo("1.0");
        assertThat(restored.correlationId()).isEqualTo("corr-123");
        assertThat(restored.payload().serviceName()).isEqualTo("payment-service");
        assertThat(restored.payload().metricValue()).isEqualTo(0.98);
    }

    @Test
    void shouldBuildDeadLetterTopicName() {
        assertThat(SentinelTopics.dltOf(SentinelTopics.ANOMALY_CORRELATED))
                .isEqualTo("anomaly.correlated.dlt");
    }
}
