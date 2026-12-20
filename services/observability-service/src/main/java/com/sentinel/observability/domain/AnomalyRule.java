package com.sentinel.observability.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "anomaly_rules")
public class AnomalyRule {

    @Id
    private UUID id;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(name = "metric_name", nullable = false, length = 128)
    private String metricName;

    @Column(name = "rule_type", nullable = false, length = 32)
    private String ruleType;

    @Column(name = "warning_threshold", nullable = false)
    private double warningThreshold;

    @Column(name = "critical_threshold", nullable = false)
    private double criticalThreshold;

    @Column(name = "window_minutes", nullable = false)
    private int windowMinutes;

    @Column(name = "min_samples", nullable = false)
    private int minSamples;

    @Column(nullable = false)
    private boolean enabled;

    protected AnomalyRule() {}

    public AnomalyRule(UUID id, String serviceName, String metricName, String ruleType,
                       double warningThreshold, double criticalThreshold, int windowMinutes, int minSamples, boolean enabled) {
        this.id = id;
        this.serviceName = serviceName;
        this.metricName = metricName;
        this.ruleType = ruleType;
        this.warningThreshold = warningThreshold;
        this.criticalThreshold = criticalThreshold;
        this.windowMinutes = windowMinutes;
        this.minSamples = minSamples;
        this.enabled = enabled;
    }

    public UUID getId() { return id; }
    public String getServiceName() { return serviceName; }
    public String getMetricName() { return metricName; }
    public String getRuleType() { return ruleType; }
    public double getWarningThreshold() { return warningThreshold; }
    public double getCriticalThreshold() { return criticalThreshold; }
    public int getWindowMinutes() { return windowMinutes; }
    public int getMinSamples() { return minSamples; }
    public boolean isEnabled() { return enabled; }
}
