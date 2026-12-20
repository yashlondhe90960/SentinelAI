package com.sentinel.evaluation.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.DiagnosisCompletedPayload;
import com.sentinel.evaluation.domain.ProcessedEvent;
import com.sentinel.evaluation.repository.ProcessedEventRepository;
import com.sentinel.evaluation.service.EvaluationPipelineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DiagnosisCompletedConsumer {

    private static final Logger log = LoggerFactory.getLogger(DiagnosisCompletedConsumer.class);
    public static final String CONSUMER_GROUP = "evaluation-online-cg";

    private final ProcessedEventRepository processedEventRepository;
    private final EvaluationPipelineService pipelineService;
    private final ObjectMapper objectMapper;

    public DiagnosisCompletedConsumer(
            ProcessedEventRepository processedEventRepository,
            EvaluationPipelineService pipelineService,
            ObjectMapper objectMapper
    ) {
        this.processedEventRepository = processedEventRepository;
        this.pipelineService = pipelineService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = SentinelTopics.DIAGNOSIS_COMPLETED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onDiagnosisCompleted(String rawJson) throws Exception {
        EventEnvelope<DiagnosisCompletedPayload> envelope = objectMapper.readValue(rawJson, new TypeReference<>() {});
        if (processedEventRepository.existsById(envelope.eventId())) {
            log.debug("Skipping duplicate diagnosis.completed eventId={}", envelope.eventId());
            return;
        }
        pipelineService.evaluateOnline(envelope.payload(), envelope.correlationId());
        processedEventRepository.save(new ProcessedEvent(envelope.eventId(), CONSUMER_GROUP));
    }
}
