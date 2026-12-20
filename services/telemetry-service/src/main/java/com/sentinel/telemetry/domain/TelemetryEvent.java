package com.sentinel.telemetry.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "telemetry_events")
public class TelemetryEvent {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "telemetry_type", nullable = false, length = 16)
    private String telemetryType;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected TelemetryEvent() {}

    public TelemetryEvent(UUID id, UUID eventId, String telemetryType, String serviceName, String environment, String correlationId, Instant eventTimestamp) {
        this.id = id;
        this.eventId = eventId;
        this.telemetryType = telemetryType;
        this.serviceName = serviceName;
        this.environment = environment;
        this.correlationId = correlationId;
        this.eventTimestamp = eventTimestamp;
        this.ingestedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getEventId() { return eventId; }
    public String getTelemetryType() { return telemetryType; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getCorrelationId() { return correlationId; }
    public Instant getEventTimestamp() { return eventTimestamp; }
    public Instant getIngestedAt() { return ingestedAt; }
}
