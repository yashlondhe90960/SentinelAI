package com.sentinel.observability.detection;

import com.sentinel.contracts.events.TelemetryIngestedPayload;
import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.AnomalyRule;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.repository.AnomalyRepository;
import com.sentinel.observability.repository.AnomalyRuleRepository;
import com.sentinel.observability.repository.ServiceNodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnomalyDetectionEngineTest {

    @Mock private AnomalyRuleRepository ruleRepository;
    @Mock private AnomalyRepository anomalyRepository;
    @Mock private ServiceNodeRepository serviceNodeRepository;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private SlidingWindowStore windowStore;
    private AnomalyDetectionEngine engine;
    private ServiceNode paymentNode;

    @BeforeEach
    void setUp() {
        windowStore = new SlidingWindowStore();
        engine = new AnomalyDetectionEngine(ruleRepository, anomalyRepository, serviceNodeRepository, windowStore, kafkaTemplate);
        paymentNode = new ServiceNode(UUID.randomUUID(), "payment-service", "prod", "SERVICE", null);
    }

    @Test
    void shouldDetectStaticThresholdAndConsumerLag() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(
                new AnomalyRule(UUID.randomUUID(), "*", "db.pool.active_ratio", "STATIC_THRESHOLD", 0.80, 0.90, 5, 1, true),
                new AnomalyRule(UUID.randomUUID(), "*", "kafka.consumer.lag", "CONSUMER_LAG", 500, 2000, 5, 1, true)
        ));

        var dbMetric = metricPayload("payment-service", "db.pool.active_ratio", 0.96, Instant.now());
        List<Anomaly> dbResult = engine.evaluate(dbMetric, paymentNode, "c1");
        assertThat(dbResult).hasSize(1);
        assertThat(dbResult.get(0).getSeverity()).isEqualTo("CRITICAL");

        var lagMetric = metricPayload("notification-service", "kafka.consumer.lag", 2500.0, Instant.now());
        List<Anomaly> lagResult = engine.evaluate(lagMetric, paymentNode, "c2");
        assertThat(lagResult).hasSize(1);
        assertThat(lagResult.get(0).getAnomalyType()).isEqualTo("CONSUMER_LAG");
    }

    @Test
    void shouldDetectRollingZScoreAndTrafficDeviation() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(
                new AnomalyRule(UUID.randomUUID(), "*", "cpu.usage", "ROLLING_ZSCORE", 2.5, 3.5, 5, 5, true),
                new AnomalyRule(UUID.randomUUID(), "*", "http.rps", "TRAFFIC_DEV", 0.5, 0.8, 5, 5, true)
        ));

        Instant now = Instant.now();
        for (int i = 0; i < 6; i++) {
            windowStore.record("payment-service", "cpu.usage", now.minusSeconds(30 - i), 40.0 + (i % 2), false);
            windowStore.record("payment-service", "http.rps", now.minusSeconds(30 - i), 100.0, false);
        }

        List<Anomaly> zAnomalies = engine.evaluate(metricPayload("payment-service", "cpu.usage", 95.0, now), paymentNode, "c3");
        assertThat(zAnomalies).hasSize(1);
        assertThat(zAnomalies.get(0).getAnomalyType()).isEqualTo("ROLLING_ZSCORE");

        List<Anomaly> trafficAnomalies = engine.evaluate(metricPayload("payment-service", "http.rps", 10.0, now), paymentNode, "c4");
        assertThat(trafficAnomalies).hasSize(1);
        assertThat(trafficAnomalies.get(0).getAnomalyType()).isEqualTo("TRAFFIC_DEV");
    }

    @Test
    void shouldDetectErrorRateAndLatencySpikeFromTraces() {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(
                new AnomalyRule(UUID.randomUUID(), "*", "http.request.error_rate", "ERROR_RATE", 0.20, 0.50, 5, 4, true),
                new AnomalyRule(UUID.randomUUID(), "*", "http.request.duration_ms", "LATENCY_SPIKE", 500.0, 1500.0, 5, 1, true)
        ));

        Instant now = Instant.now();
        for (int i = 0; i < 3; i++) {
            windowStore.record("payment-service", "http.request.error_rate", now.minusSeconds(10 - i), 1.0, true);
        }
        TelemetryIngestedPayload trace = new TelemetryIngestedPayload(
                UUID.randomUUID(), "TRACE", "payment-service", "prod", now,
                "t-1", "s-1", null, null, null, null, null, null, "POST /pay", 2200L, "ERROR", Map.of()
        );

        List<Anomaly> results = engine.evaluate(trace, paymentNode, "c5");
        assertThat(results).extracting(Anomaly::getAnomalyType)
                .containsExactlyInAnyOrder("LATENCY_SPIKE", "ERROR_RATE");
    }

    private TelemetryIngestedPayload metricPayload(String svc, String metric, double val, Instant ts) {
        return new TelemetryIngestedPayload(
                UUID.randomUUID(), "METRIC", svc, "prod", ts,
                null, null, null, null, null, metric, val, "unit", null, null, null, Map.of()
        );
    }
}
