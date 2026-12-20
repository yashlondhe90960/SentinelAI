package com.sentinel.telemetry.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "metric_records")
public class MetricRecord {

    @Id
    private UUID id;

    @Column(name = "telemetry_event_id", nullable = false)
    private UUID telemetryEventId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String environment;

    @Column(name = "metric_name", nullable = false, length = 128)
    private String metricName;

    @Column(name = "metric_value", nullable = false)
    private double metricValue;

    @Column(length = 64)
    private String unit;

    @Column(name = "tags_json")
    private String tagsJson;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    protected MetricRecord() {}

    public MetricRecord(UUID id, UUID telemetryEventId, String serviceName, String environment, String metricName,
                        double metricValue, String unit, String tagsJson, Instant eventTimestamp) {
        this.id = id;
        this.telemetryEventId = telemetryEventId;
        this.serviceName = serviceName;
        this.environment = environment;
        this.metricName = metricName;
        this.metricValue = metricValue;
        this.unit = unit;
        this.tagsJson = tagsJson;
        this.eventTimestamp = eventTimestamp;
    }

    public UUID getId() { return id; }
    public UUID getTelemetryEventId() { return telemetryEventId; }
    public String getServiceName() { return serviceName; }
    public String getEnvironment() { return environment; }
    public String getMetricName() { return metricName; }
    public double getMetricValue() { return metricValue; }
    public String getUnit() { return unit; }
    public String getTagsJson() { return tagsJson; }
    public Instant getEventTimestamp() { return eventTimestamp; }
}
