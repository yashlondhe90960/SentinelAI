package com.sentinel.diagnosis.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.AnomalyCorrelatedPayload;
import com.sentinel.diagnosis.repository.ProcessedEventRepository;
import com.sentinel.diagnosis.service.AiDiagnosisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnomalyCorrelatedConsumerTest {

    @Mock private ProcessedEventRepository processedEventRepository;
    @Mock private AiDiagnosisService diagnosisService;

    @Test
    void shouldSkipDuplicateCorrelatedAnomalyEvent() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        AnomalyCorrelatedConsumer consumer = new AnomalyCorrelatedConsumer(processedEventRepository, diagnosisService, mapper);

        AnomalyCorrelatedPayload payload = new AnomalyCorrelatedPayload(
                UUID.randomUUID(), UUID.randomUUID(), "payment-service", "prod",
                List.of(UUID.randomUUID()), List.of("payment-service", "order-service"),
                0.85, "Shared trace", Instant.now().minusSeconds(60), Instant.now()
        );
        EventEnvelope<AnomalyCorrelatedPayload> envelope = EventEnvelope.of(
                SentinelTopics.ANOMALY_CORRELATED, "corr-dup", "observability-service", payload
        );
        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(true);

        consumer.onAnomalyCorrelated(mapper.writeValueAsString(envelope));

        verify(diagnosisService, never()).diagnoseCorrelatedAnomaly(any(), any());
        verify(processedEventRepository, never()).save(any());
    }
}
