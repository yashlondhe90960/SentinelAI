package com.sentinel.observability.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.TelemetryIngestedPayload;
import com.sentinel.observability.detection.AnomalyDetectionEngine;
import com.sentinel.observability.detection.CrossServiceCorrelator;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.repository.ProcessedEventRepository;
import com.sentinel.observability.service.ServiceTopologyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TelemetryEventConsumerTest {

    @Mock private ProcessedEventRepository processedEventRepository;
    @Mock private ServiceTopologyService topologyService;
    @Mock private AnomalyDetectionEngine anomalyDetectionEngine;
    @Mock private CrossServiceCorrelator crossServiceCorrelator;

    private TelemetryEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new TelemetryEventConsumer(
                processedEventRepository, topologyService, anomalyDetectionEngine, crossServiceCorrelator, new ObjectMapper()
        );
    }

    @Test
    void shouldProcessNewEventAndInvokeDetectionEngine() {
        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                UUID.randomUUID(), "METRIC", "order-service", "prod", Instant.now(),
                null, null, null, null, null, "http.request.duration_ms", 120.0, "ms", null, null, null, Map.of()
        );
        EventEnvelope<TelemetryIngestedPayload> envelope = EventEnvelope.of(SentinelTopics.TELEMETRY_INGESTED, "c1", "telemetry-service", payload);
        ServiceNode node = new ServiceNode(UUID.randomUUID(), "order-service", "prod", "SERVICE", null);

        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(false);
        when(topologyService.ensureServiceExists(eq("order-service"), eq("prod"), any())).thenReturn(node);
        when(anomalyDetectionEngine.evaluate(payload, node, "c1")).thenReturn(List.of());

        consumer.handleEnvelope(envelope);

        verify(anomalyDetectionEngine).evaluate(payload, node, "c1");
        verify(processedEventRepository).save(any());
    }

    @Test
    void shouldSkipDuplicateEvent() {
        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                UUID.randomUUID(), "METRIC", "order-service", "prod", Instant.now(),
                null, null, null, null, null, "http.request.duration_ms", 120.0, "ms", null, null, null, Map.of()
        );
        EventEnvelope<TelemetryIngestedPayload> envelope = EventEnvelope.of(SentinelTopics.TELEMETRY_INGESTED, "c1", "telemetry-service", payload);
        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(true);

        consumer.handleEnvelope(envelope);

        verify(anomalyDetectionEngine, never()).evaluate(any(), any(), any());
        verify(processedEventRepository, never()).save(any());
    }
}
