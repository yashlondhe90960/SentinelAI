package com.sentinel.evaluation.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.DiagnosisCompletedPayload;
import com.sentinel.evaluation.repository.ProcessedEventRepository;
import com.sentinel.evaluation.service.EvaluationPipelineService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiagnosisCompletedConsumerTest {

    @Mock private ProcessedEventRepository processedEventRepository;
    @Mock private EvaluationPipelineService pipelineService;

    @Test
    void shouldSkipDuplicateDiagnosisCompletedEvent() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        DiagnosisCompletedConsumer consumer = new DiagnosisCompletedConsumer(processedEventRepository, pipelineService, mapper);

        DiagnosisCompletedPayload payload = new DiagnosisCompletedPayload(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "payment-service",
                "COMPLETED", "gemini-2.5-flash", "v1.0.0", 0.2, 1200L, 300, 100,
                Map.of(), "Summary", List.of(), List.of("payment-service"), List.of("Check DB"),
                List.of(), List.of(), "HIGH"
        );
        EventEnvelope<DiagnosisCompletedPayload> envelope = EventEnvelope.of(
                SentinelTopics.DIAGNOSIS_COMPLETED, "corr-dup", "ai-diagnosis-service", payload
        );
        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(true);

        consumer.onDiagnosisCompleted(mapper.writeValueAsString(envelope));

        verify(pipelineService, never()).evaluateOnline(any(), any());
        verify(processedEventRepository, never()).save(any());
    }
}
