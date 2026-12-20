package com.sentinel.observability.detection;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.CorrelationGroup;
import com.sentinel.observability.domain.ServiceDependency;
import com.sentinel.observability.domain.ServiceNode;
import com.sentinel.observability.repository.AnomalyRepository;
import com.sentinel.observability.repository.CorrelationGroupRepository;
import com.sentinel.observability.repository.ServiceDependencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrossServiceCorrelatorTest {

    @Mock private AnomalyRepository anomalyRepository;
    @Mock private ServiceDependencyRepository dependencyRepository;
    @Mock private CorrelationGroupRepository correlationGroupRepository;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private CrossServiceCorrelator correlator;

    @BeforeEach
    void setUp() {
        correlator = new CrossServiceCorrelator(
                anomalyRepository, dependencyRepository, correlationGroupRepository, kafkaTemplate, new ObjectMapper()
        );
    }

    @Test
    void shouldCorrelateConnectedServicesWithSharedTraceAndPickDeepestRoot() {
        ServiceNode order = new ServiceNode(UUID.randomUUID(), "order-service", "prod", "SERVICE", null);
        ServiceNode payment = new ServiceNode(UUID.randomUUID(), "payment-service", "prod", "SERVICE", null);
        ServiceDependency edge = new ServiceDependency(UUID.randomUUID(), order, payment, "SYNC_HTTP");

        Instant now = Instant.now();
        Anomaly paymentAnomaly = new Anomaly(
                UUID.randomUUID(), payment.getId(), "payment-service", "prod",
                "STATIC_THRESHOLD", "db.pool.active_ratio", 0.99, 0.80, "CRITICAL", "trace-99", "corr-99", null, now.minusSeconds(5)
        );
        Anomaly orderAnomaly = new Anomaly(
                UUID.randomUUID(), order.getId(), "order-service", "prod",
                "LATENCY_SPIKE", "http.request.duration_ms", 4200.0, 500.0, "CRITICAL", "trace-99", "corr-99", null, now
        );

        when(anomalyRepository.findByDetectedAtAfterOrderByDetectedAtDesc(any())).thenReturn(List.of(paymentAnomaly));
        when(dependencyRepository.findAll()).thenReturn(List.of(edge));

        Optional<CorrelationGroup> result = correlator.correlate(orderAnomaly);

        assertThat(result).isPresent();
        assertThat(result.get().getCandidateRootService()).isEqualTo("payment-service");
        assertThat(result.get().getCorrelationScore()).isGreaterThanOrEqualTo(0.85);
    }

    @Test
    void shouldNotCorrelateUnrelatedServicesSolelyDueToTimeProximity() {
        Instant now = Instant.now();
        Anomaly a1 = new Anomaly(
                UUID.randomUUID(), UUID.randomUUID(), "inventory-service", "prod",
                "STATIC_THRESHOLD", "jvm.memory.used_ratio", 0.92, 0.80, "CRITICAL", "trace-A", "corr-A", null, now.minusSeconds(2)
        );
        Anomaly a2 = new Anomaly(
                UUID.randomUUID(), UUID.randomUUID(), "notification-service", "prod",
                "CONSUMER_LAG", "kafka.consumer.lag", 3000.0, 500.0, "CRITICAL", "trace-B", "corr-B", null, now
        );

        when(anomalyRepository.findByDetectedAtAfterOrderByDetectedAtDesc(any())).thenReturn(List.of(a1));
        when(dependencyRepository.findAll()).thenReturn(List.of());

        Optional<CorrelationGroup> result = correlator.correlate(a2);

        assertThat(result).isEmpty();
    }
}
