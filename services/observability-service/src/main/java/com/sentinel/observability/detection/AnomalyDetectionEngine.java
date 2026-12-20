package com.sentinel.observability.detection;

import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.AnomalyDetectedPayload;
import com.sentinel.contracts.events.TelemetryIngestedPayload;
import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.AnomalyRule;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.repository.AnomalyRepository;
import com.sentinel.observability.repository.AnomalyRuleRepository;
import com.sentinel.observability.repository.ServiceNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pure-Java deterministic anomaly detection engine.
 * Supports: STATIC_THRESHOLD, ROLLING_ZSCORE, ERROR_RATE, LATENCY_SPIKE, TRAFFIC_DEV, CONSUMER_LAG.
 */
@Service
public class AnomalyDetectionEngine {

    private static final Logger log = LoggerFactory.getLogger(AnomalyDetectionEngine.class);
    private static final String PRODUCER = "observability-service";

    private final AnomalyRuleRepository ruleRepository;
    private final AnomalyRepository anomalyRepository;
    private final ServiceNodeRepository serviceNodeRepository;
    private final SlidingWindowStore windowStore;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AnomalyDetectionEngine(
            AnomalyRuleRepository ruleRepository,
            AnomalyRepository anomalyRepository,
            ServiceNodeRepository serviceNodeRepository,
            SlidingWindowStore windowStore,
            KafkaTemplate<String, Object> kafkaTemplate
    ) {
        this.ruleRepository = ruleRepository;
        this.anomalyRepository = anomalyRepository;
        this.serviceNodeRepository = serviceNodeRepository;
        this.windowStore = windowStore;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public List<Anomaly> evaluate(TelemetryIngestedPayload telemetry, ServiceNode serviceNode, String correlationId) {
        Instant ts = telemetry.eventTimestamp() != null ? telemetry.eventTimestamp() : Instant.now();
        List<AnomalyRule> rules = ruleRepository.findByEnabledTrue();
        List<Anomaly> detected = new ArrayList<>();

        switch (telemetry.telemetryType()) {
            case "METRIC" -> {
                if (telemetry.metricName() != null && telemetry.metricValue() != null) {
                    evaluateMetric(telemetry, serviceNode, correlationId, ts, rules, detected);
                }
            }
            case "LOG" -> {
                boolean isError = "ERROR".equalsIgnoreCase(telemetry.logLevel()) || "FATAL".equalsIgnoreCase(telemetry.logLevel());
                windowStore.record(telemetry.serviceName(), "http.request.error_rate", ts, isError ? 1.0 : 0.0, isError);
                evaluateErrorRate(telemetry, serviceNode, correlationId, ts, rules, detected);
            }
            case "TRACE" -> {
                boolean isError = !"OK".equalsIgnoreCase(telemetry.status());
                windowStore.record(telemetry.serviceName(), "http.request.error_rate", ts, isError ? 1.0 : 0.0, isError);
                if (telemetry.durationMs() != null) {
                    windowStore.record(telemetry.serviceName(), "http.request.duration_ms", ts, telemetry.durationMs().doubleValue(), isError);
                    evaluateLatencySpike(telemetry, serviceNode, correlationId, ts, rules, telemetry.durationMs().doubleValue(), detected);
                }
                evaluateErrorRate(telemetry, serviceNode, correlationId, ts, rules, detected);
            }
            default -> log.debug("Ignoring unknown telemetry type {}", telemetry.telemetryType());
        }

        if (!detected.isEmpty()) {
            boolean hasCritical = detected.stream().anyMatch(a -> "CRITICAL".equals(a.getSeverity()));
            serviceNode.setHealthStatus(hasCritical ? "DOWN" : "DEGRADED");
            serviceNodeRepository.save(serviceNode);
        }

        return detected;
    }

    private void evaluateMetric(TelemetryIngestedPayload telemetry, ServiceNode node, String corrId,
                                Instant ts, List<AnomalyRule> rules, List<Anomaly> out) {
        String metric = telemetry.metricName();
        double val = telemetry.metricValue();

        List<AnomalyRule> matching = rules.stream()
                .filter(r -> r.getMetricName().equals(metric))
                .filter(r -> "*".equals(r.getServiceName()) || r.getServiceName().equals(telemetry.serviceName()))
                .toList();

        List<SlidingWindowStore.Sample> priorWindow = windowStore.getWindow(
                telemetry.serviceName(), metric, ts.minus(10, ChronoUnit.MINUTES)
        );
        windowStore.record(telemetry.serviceName(), metric, ts, val, false);

        for (AnomalyRule rule : matching) {
            switch (rule.getRuleType()) {
                case "STATIC_THRESHOLD", "CONSUMER_LAG" -> {
                    String severity = classifyThreshold(val, rule.getWarningThreshold(), rule.getCriticalThreshold());
                    if (severity != null) {
                        out.add(recordAnomaly(node, telemetry, corrId, rule.getRuleType(), metric, val, rule.getWarningThreshold(), severity, ts));
                    }
                }
                case "ROLLING_ZSCORE" -> {
                    if (priorWindow.size() >= rule.getMinSamples()) {
                        double mean = priorWindow.stream().mapToDouble(SlidingWindowStore.Sample::value).average().orElse(0.0);
                        double variance = priorWindow.stream().mapToDouble(s -> Math.pow(s.value() - mean, 2)).average().orElse(0.0);
                        double stdDev = Math.sqrt(variance);
                        if (stdDev > 1e-6) {
                            double z = Math.abs(val - mean) / stdDev;
                            String severity = classifyThreshold(z, rule.getWarningThreshold(), rule.getCriticalThreshold());
                            if (severity != null) {
                                out.add(recordAnomaly(node, telemetry, corrId, "ROLLING_ZSCORE", metric, val, mean, severity, ts));
                            }
                        }
                    }
                }
                case "TRAFFIC_DEV" -> {
                    if (priorWindow.size() >= rule.getMinSamples()) {
                        double mean = priorWindow.stream().mapToDouble(SlidingWindowStore.Sample::value).average().orElse(0.0);
                        if (mean > 1e-6) {
                            double deviationRatio = Math.abs(val - mean) / mean;
                            String severity = classifyThreshold(deviationRatio, rule.getWarningThreshold(), rule.getCriticalThreshold());
                            if (severity != null) {
                                out.add(recordAnomaly(node, telemetry, corrId, "TRAFFIC_DEV", metric, val, mean, severity, ts));
                            }
                        }
                    }
                }
                case "LATENCY_SPIKE" -> evaluateLatencyWithRule(telemetry, node, corrId, ts, val, rule, priorWindow, out);
                default -> { /* handled elsewhere */ }
            }
        }
    }

    private void evaluateLatencySpike(TelemetryIngestedPayload telemetry, ServiceNode node, String corrId,
                                      Instant ts, List<AnomalyRule> rules, double durationMs, List<Anomaly> out) {
        List<SlidingWindowStore.Sample> window = windowStore.getWindow(
                telemetry.serviceName(), "http.request.duration_ms", ts.minus(5, ChronoUnit.MINUTES)
        );
        rules.stream()
                .filter(r -> "LATENCY_SPIKE".equals(r.getRuleType()))
                .filter(r -> "*".equals(r.getServiceName()) || r.getServiceName().equals(telemetry.serviceName()))
                .forEach(rule -> evaluateLatencyWithRule(telemetry, node, corrId, ts, durationMs, rule, window, out));
    }

    private void evaluateLatencyWithRule(TelemetryIngestedPayload telemetry, ServiceNode node, String corrId,
                                         Instant ts, double durationMs, AnomalyRule rule,
                                         List<SlidingWindowStore.Sample> window, List<Anomaly> out) {
        double baseline = window.isEmpty() ? rule.getWarningThreshold()
                : window.stream().mapToDouble(SlidingWindowStore.Sample::value).average().orElse(rule.getWarningThreshold());
        String severity = classifyThreshold(durationMs, rule.getWarningThreshold(), rule.getCriticalThreshold());
        if (severity != null) {
            out.add(recordAnomaly(node, telemetry, corrId, "LATENCY_SPIKE", "http.request.duration_ms", durationMs, baseline, severity, ts));
        }
    }

    private void evaluateErrorRate(TelemetryIngestedPayload telemetry, ServiceNode node, String corrId,
                                   Instant ts, List<AnomalyRule> rules, List<Anomaly> out) {
        rules.stream()
                .filter(r -> "ERROR_RATE".equals(r.getRuleType()))
                .filter(r -> "*".equals(r.getServiceName()) || r.getServiceName().equals(telemetry.serviceName()))
                .forEach(rule -> {
                    List<SlidingWindowStore.Sample> window = windowStore.getWindow(
                            telemetry.serviceName(), "http.request.error_rate", ts.minus(rule.getWindowMinutes(), ChronoUnit.MINUTES)
                    );
                    if (window.size() >= rule.getMinSamples()) {
                        long errors = window.stream().filter(SlidingWindowStore.Sample::error).count();
                        double errorRate = (double) errors / window.size();
                        String severity = classifyThreshold(errorRate, rule.getWarningThreshold(), rule.getCriticalThreshold());
                        if (severity != null) {
                            out.add(recordAnomaly(node, telemetry, corrId, "ERROR_RATE", "http.request.error_rate", errorRate, rule.getWarningThreshold(), severity, ts));
                        }
                    }
                });
    }

    private String classifyThreshold(double value, double warning, double critical) {
        if (value >= critical) return "CRITICAL";
        if (value >= warning) return "HIGH";
        return null;
    }

    private Anomaly recordAnomaly(ServiceNode node, TelemetryIngestedPayload telemetry, String corrId,
                                  String type, String metricName, double observed, Double baseline,
                                  String severity, Instant ts) {
        Anomaly anomaly = new Anomaly(
                UUID.randomUUID(), node.getId(), telemetry.serviceName(), telemetry.environment(),
                type, metricName, observed, baseline, severity, telemetry.traceId(), corrId, null, ts
        );
        anomalyRepository.save(anomaly);

        AnomalyDetectedPayload payload = new AnomalyDetectedPayload(
                anomaly.getId(), anomaly.getServiceName(), anomaly.getEnvironment(), anomaly.getAnomalyType(),
                anomaly.getMetricName(), anomaly.getObservedValue(), anomaly.getBaselineValue(),
                anomaly.getSeverity(), anomaly.getTraceId(), anomaly.getDetectedAt()
        );
        EventEnvelope<AnomalyDetectedPayload> envelope = EventEnvelope.of(
                SentinelTopics.ANOMALY_DETECTED, corrId, PRODUCER, payload
        );
        kafkaTemplate.send(SentinelTopics.ANOMALY_DETECTED, anomaly.getServiceName(), envelope);
        return anomaly;
    }
}
