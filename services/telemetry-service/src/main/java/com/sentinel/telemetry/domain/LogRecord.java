package com.sentinel.telemetry.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "log_records")
public class LogRecord {

    @Id
    private UUID id;

    @Column(name = "telemetry_event_id", nullable = false)
    private UUID telemetryEventId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "log_level", nullable = false, length = 16)
    private String logLevel;

    @Column(nullable = false)
    private String message;

    @Column(name = "trace_id", length = 128)
    private String traceId;

    @Column(name = "span_id", length = 128)
    private String spanId;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "metadata_json")
    private String metadataJson;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    protected LogRecord() {}

    public LogRecord(UUID id, UUID telemetryEventId, String serviceName, String environment, String logLevel,
                     String message, String traceId, String spanId, String correlationId, String metadataJson, Instant eventTimestamp) {
        this.id = id;
        this.telemetryEventId = telemetryEventId;
        this.serviceName = serviceName;
        this.environment = environment;
        this.logLevel = logLevel;
        this.message = message;
        this.traceId = traceId;
        this.spanId = spanId;
        this.correlationId = correlationId;
        this.metadataJson = metadataJson;
        this.eventTimestamp = eventTimestamp;
    }

    public UUID getId() { return id; }
    public UUID getTelemetryEventId() { return telemetryEventId; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getLogLevel() { return logLevel; }
    public String getMessage() { return message; }
    public String getTraceId() { return traceId; }
    public String getSpanId() { return spanId; }
    public String getCorrelationId() { return correlationId; }
    public String getMetadataJson() { return metadataJson; }
    public Instant getEventTimestamp() { return eventTimestamp; }
}
