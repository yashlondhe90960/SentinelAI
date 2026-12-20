package com.sentinel.observability.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.TelemetryIngestedPayload;
import com.sentinel.observability.detection.AnomalyDetectionEngine;
import com.sentinel.observability.detection.CrossServiceCorrelator;
import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.ProcessedEvent;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.repository.ProcessedEventRepository;
import com.sentinel.observability.service.ServiceTopologyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class TelemetryEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TelemetryEventConsumer.class);
    public static final String CONSUMER_GROUP = "observability-telemetry-cg";

    private final ProcessedEventRepository processedEventRepository;
    private final ServiceTopologyService topologyService;
    private final AnomalyDetectionEngine anomalyDetectionEngine;
    private final CrossServiceCorrelator crossServiceCorrelator;
    private final ObjectMapper objectMapper;

    public TelemetryEventConsumer(
            ProcessedEventRepository processedEventRepository,
            ServiceTopologyService topologyService,
            AnomalyDetectionEngine anomalyDetectionEngine,
            CrossServiceCorrelator crossServiceCorrelator,
            ObjectMapper objectMapper
    ) {
        this.processedEventRepository = processedEventRepository;
        this.topologyService = topologyService;
        this.anomalyDetectionEngine = anomalyDetectionEngine;
        this.crossServiceCorrelator = crossServiceCorrelator;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = SentinelTopics.TELEMETRY_INGESTED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTelemetryIngested(String rawJson) throws Exception {
        EventEnvelope<TelemetryIngestedPayload> envelope = objectMapper.readValue(rawJson, new TypeReference<>() {});
        handleEnvelope(envelope);
    }

    @Transactional
    public void handleEnvelope(EventEnvelope<TelemetryIngestedPayload> envelope) {
        if (processedEventRepository.existsById(envelope.eventId())) {
            log.debug("Skipping already processed eventId={}", envelope.eventId());
            return;
        }
        TelemetryIngestedPayload payload = envelope.payload();
        ServiceNode node = topologyService.ensureServiceExists(payload.serviceName(), payload.environment(), payload.eventTimestamp());
        List<Anomaly> detected = anomalyDetectionEngine.evaluate(payload, node, envelope.correlationId());
        for (Anomaly anomaly : detected) {
            crossServiceCorrelator.correlate(anomaly);
        }
        processedEventRepository.save(new ProcessedEvent(envelope.eventId(), CONSUMER_GROUP));
    }
}
