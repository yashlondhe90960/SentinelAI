package com.sentinel.telemetry.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.telemetry.dto.TelemetryDtos.IngestResponse;
import com.sentinel.telemetry.dto.TelemetryDtos.MetricIngestRequest;
import com.sentinel.telemetry.repository.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TelemetryIngestionServiceTest {

    @Mock private TelemetryEventRepository telemetryEventRepository;
    @Mock private LogRecordRepository logRecordRepository;
    @Mock private MetricRecordRepository metricRecordRepository;
    @Mock private TraceRecordRepository traceRecordRepository;
    @Mock private DeploymentEventRepository deploymentEventRepository;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private TelemetryIngestionService service;

    @BeforeEach
    void setUp() {
        service = new TelemetryIngestionService(
                telemetryEventRepository, logRecordRepository, metricRecordRepository,
                traceRecordRepository, deploymentEventRepository, kafkaTemplate, new ObjectMapper()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPersistMetricAndPublishToKafka() {
        UUID eventId = UUID.randomUUID();
        when(telemetryEventRepository.existsByEventId(eventId)).thenReturn(false);
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));

        IngestResponse res = service.ingestMetric(new MetricIngestRequest(
                eventId, Instant.now(), "payment-service", "prod", "db.pool.active_ratio", 0.95, "ratio", "corr-1", Map.of()
        ));

        assertThat(res.duplicate()).isFalse();
        assertThat(res.id()).isNotNull();
        verify(metricRecordRepository).save(any());
        verify(kafkaTemplate).send(any(ProducerRecord.class));
    }

    @Test
    void shouldDeduplicateByEventIdWithoutRepublishing() {
        UUID eventId = UUID.randomUUID();
        when(telemetryEventRepository.existsByEventId(eventId)).thenReturn(true);

        IngestResponse res = service.ingestMetric(new MetricIngestRequest(
                eventId, Instant.now(), "payment-service", "prod", "db.pool.active_ratio", 0.95, "ratio", "corr-1", Map.of()
        ));

        assertThat(res.duplicate()).isTrue();
        verify(metricRecordRepository, never()).save(any());
        verify(kafkaTemplate, never()).send(any(ProducerRecord.class));
    }
}
