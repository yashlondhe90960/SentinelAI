package com.sentinel.telemetry.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trace_records")
public class TraceRecord {

    @Id
    private UUID id;

    @Column(name = "telemetry_event_id", nullable = false)
    private UUID telemetryEventId;

    @Column(name = "trace_id", nullable = false, length = 128)
    private String traceId;

    @Column(name = "span_id", nullable = false, length = 128)
    private String spanId;

    @Column(name = "parent_span_id", length = 128)
    private String parentSpanId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "operation_name", nullable = false, length = 255)
    private String operationName;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    protected TraceRecord() {}

    public TraceRecord(UUID id, UUID telemetryEventId, String traceId, String spanId, String parentSpanId,
                       String serviceName, String environment, String operationName, Instant startTime,
                       long durationMs, String status, String correlationId) {
        this.id = id;
        this.telemetryEventId = telemetryEventId;
        this.traceId = traceId;
        this.spanId = spanId;
        this.parentSpanId = parentSpanId;
        this.serviceName = serviceName;
        this.environment = environment;
        this.operationName = operationName;
        this.startTime = startTime;
        this.durationMs = durationMs;
        this.status = status;
        this.correlationId = correlationId;
    }

    public UUID getId() { return id; }
    public UUID getTelemetryEventId() { return telemetryEventId; }
    public String getTraceId() { return traceId; }
    public String getSpanId() { return spanId; }
    public String getParentSpanId() { return parentSpanId; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getOperationName() { return operationName; }
    public Instant getStartTime() { return startTime; }
    public long getDurationMs() { return durationMs; }
    public String getStatus() { return status; }
    public String getCorrelationId() { return correlationId; }
}
