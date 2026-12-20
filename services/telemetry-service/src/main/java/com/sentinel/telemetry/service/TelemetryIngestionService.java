package com.sentinel.telemetry.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.TelemetryIngestedPayload;
import com.sentinel.telemetry.domain.*;
import com.sentinel.telemetry.dto.TelemetryDtos.*;
import com.sentinel.telemetry.repository.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TelemetryIngestionService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryIngestionService.class);
    private static final String PRODUCER = "telemetry-service";

    private final TelemetryEventRepository telemetryEventRepository;
    private final LogRecordRepository logRecordRepository;
    private final MetricRecordRepository metricRecordRepository;
    private final TraceRecordRepository traceRecordRepository;
    private final DeploymentEventRepository deploymentEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public TelemetryIngestionService(
            TelemetryEventRepository telemetryEventRepository,
            LogRecordRepository logRecordRepository,
            MetricRecordRepository metricRecordRepository,
            TraceRecordRepository traceRecordRepository,
            DeploymentEventRepository deploymentEventRepository,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper
    ) {
        this.telemetryEventRepository = telemetryEventRepository;
        this.logRecordRepository = logRecordRepository;
        this.metricRecordRepository = metricRecordRepository;
        this.traceRecordRepository = traceRecordRepository;
        this.deploymentEventRepository = deploymentEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public IngestResponse ingestLog(LogIngestRequest req) {
        UUID eventId = req.eventId() != null ? req.eventId() : UUID.randomUUID();
        if (telemetryEventRepository.existsByEventId(eventId)) {
            return new IngestResponse(null, eventId, true);
        }
        UUID telemetryId = UUID.randomUUID();
        String corrId = req.correlationId() != null ? req.correlationId() : UUID.randomUUID().toString();

        telemetryEventRepository.save(new TelemetryEvent(
                telemetryId, eventId, "LOG", req.serviceName(), req.environment(), corrId, req.timestamp()
        ));
        logRecordRepository.save(new LogRecord(
                UUID.randomUUID(), telemetryId, req.serviceName(), req.environment(),
                req.logLevel(), req.message(), req.traceId(), req.spanId(), corrId,
                toJson(req.metadata()), req.timestamp()
        ));

        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                telemetryId, "LOG", req.serviceName(), req.environment(), req.timestamp(),
                req.traceId(), req.spanId(), null, req.logLevel(), req.message(),
                null, null, null, null, null, null, req.metadata()
        );
        publishEvent(req.serviceName(), corrId, payload);
        return new IngestResponse(telemetryId, eventId, false);
    }

    @Transactional
    public IngestResponse ingestMetric(MetricIngestRequest req) {
        UUID eventId = req.eventId() != null ? req.eventId() : UUID.randomUUID();
        if (telemetryEventRepository.existsByEventId(eventId)) {
            return new IngestResponse(null, eventId, true);
        }
        UUID telemetryId = UUID.randomUUID();
        String corrId = req.correlationId() != null ? req.correlationId() : UUID.randomUUID().toString();

        telemetryEventRepository.save(new TelemetryEvent(
                telemetryId, eventId, "METRIC", req.serviceName(), req.environment(), corrId, req.timestamp()
        ));
        metricRecordRepository.save(new MetricRecord(
                UUID.randomUUID(), telemetryId, req.serviceName(), req.environment(),
                req.metricName(), req.metricValue(), req.unit(), toJson(req.tags()), req.timestamp()
        ));

        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                telemetryId, "METRIC", req.serviceName(), req.environment(), req.timestamp(),
                null, null, null, null, null,
                req.metricName(), req.metricValue(), req.unit(), null, null, null, req.tags()
        );
        publishEvent(req.serviceName(), corrId, payload);
        return new IngestResponse(telemetryId, eventId, false);
    }

    @Transactional
    public IngestResponse ingestTrace(TraceIngestRequest req) {
        UUID eventId = req.eventId() != null ? req.eventId() : UUID.randomUUID();
        if (telemetryEventRepository.existsByEventId(eventId)) {
            return new IngestResponse(null, eventId, true);
        }
        UUID telemetryId = UUID.randomUUID();
        String corrId = req.correlationId() != null ? req.correlationId() : UUID.randomUUID().toString();

        telemetryEventRepository.save(new TelemetryEvent(
                telemetryId, eventId, "TRACE", req.serviceName(), req.environment(), corrId, req.startTime()
        ));
        traceRecordRepository.save(new TraceRecord(
                UUID.randomUUID(), telemetryId, req.traceId(), req.spanId(), req.parentSpanId(),
                req.serviceName(), req.environment(), req.operationName(), req.startTime(),
                req.durationMs(), req.status(), corrId
        ));

        TelemetryIngestedPayload payload = new TelemetryIngestedPayload(
                telemetryId, "TRACE", req.serviceName(), req.environment(), req.startTime(),
                req.traceId(), req.spanId(), req.parentSpanId(), null, null,
                null, null, null, req.operationName(), req.durationMs(), req.status(), null
        );
        publishEvent(req.serviceName(), corrId, payload);
        return new IngestResponse(telemetryId, eventId, false);
    }

    @Transactional
    public DeploymentEvent recordDeployment(DeploymentIngestRequest req) {
        Instant deployedAt = req.deployedAt() != null ? req.deployedAt() : Instant.now();
        return deploymentEventRepository.save(new DeploymentEvent(
                UUID.randomUUID(), req.serviceName(), req.environment(), req.version(),
                req.deployedBy(), toJson(req.metadata()), deployedAt
        ));
    }

    public BatchIngestResponse ingestLogsBatch(List<LogIngestRequest> items) {
        int accepted = 0, duplicates = 0;
        for (LogIngestRequest item : items) {
            if (ingestLog(item).duplicate()) duplicates++; else accepted++;
        }
        return new BatchIngestResponse(accepted, duplicates);
    }

    public BatchIngestResponse ingestMetricsBatch(List<MetricIngestRequest> items) {
        int accepted = 0, duplicates = 0;
        for (MetricIngestRequest item : items) {
            if (ingestMetric(item).duplicate()) duplicates++; else accepted++;
        }
        return new BatchIngestResponse(accepted, duplicates);
    }

    public BatchIngestResponse ingestTracesBatch(List<TraceIngestRequest> items) {
        int accepted = 0, duplicates = 0;
        for (TraceIngestRequest item : items) {
            if (ingestTrace(item).duplicate()) duplicates++; else accepted++;
        }
        return new BatchIngestResponse(accepted, duplicates);
    }

    private void publishEvent(String key, String correlationId, TelemetryIngestedPayload payload) {
        EventEnvelope<TelemetryIngestedPayload> envelope = EventEnvelope.of(
                SentinelTopics.TELEMETRY_INGESTED, correlationId, PRODUCER, payload
        );
        ProducerRecord<String, Object> record = new ProducerRecord<>(SentinelTopics.TELEMETRY_INGESTED, key, envelope);
        record.headers().add(SentinelTopics.CORRELATION_ID_HEADER, correlationId.getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(record).whenComplete((res, ex) -> {
            if (ex != null) {
                log.error("Failed to publish telemetry.ingested for service={}: {}", key, ex.getMessage());
            }
        });
    }

    private String toJson(Map<String, Object> map) {
        if (map == null || map.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
