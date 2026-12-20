package com.sentinel.diagnosis.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.AnomalyCorrelatedPayload;
import com.sentinel.diagnosis.domain.ProcessedEvent;
import com.sentinel.diagnosis.repository.ProcessedEventRepository;
import com.sentinel.diagnosis.service.AiDiagnosisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AnomalyCorrelatedConsumer {

    private static final Logger log = LoggerFactory.getLogger(AnomalyCorrelatedConsumer.class);
    public static final String CONSUMER_GROUP = "ai-diagnosis-cg";

    private final ProcessedEventRepository processedEventRepository;
    private final AiDiagnosisService diagnosisService;
    private final ObjectMapper objectMapper;

    public AnomalyCorrelatedConsumer(
            ProcessedEventRepository processedEventRepository,
            AiDiagnosisService diagnosisService,
            ObjectMapper objectMapper
    ) {
        this.processedEventRepository = processedEventRepository;
        this.diagnosisService = diagnosisService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = SentinelTopics.ANOMALY_CORRELATED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onAnomalyCorrelated(String rawJson) throws Exception {
        EventEnvelope<AnomalyCorrelatedPayload> envelope = objectMapper.readValue(rawJson, new TypeReference<>() {});
        if (processedEventRepository.existsById(envelope.eventId())) {
            log.debug("Skipping duplicate anomaly.correlated eventId={}", envelope.eventId());
            return;
        }
        diagnosisService.diagnoseCorrelatedAnomaly(envelope.payload(), envelope.correlationId());
        processedEventRepository.save(new ProcessedEvent(envelope.eventId(), CONSUMER_GROUP));
    }
}
