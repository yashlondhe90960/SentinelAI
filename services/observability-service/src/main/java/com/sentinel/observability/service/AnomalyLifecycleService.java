package com.sentinel.observability.service;

import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.AnomalyRule;
import com.sentinel.observability.domain.CorrelationGroup;
import com.sentinel.observability.repository.AnomalyRepository;
import com.sentinel.observability.repository.AnomalyRuleRepository;
import com.sentinel.observability.repository.CorrelationGroupRepository;
import com.sentinel.observability.repository.ServiceNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AnomalyLifecycleService {

    private static final Set<String> VALID_STATUSES = Set.of("DETECTED", "INVESTIGATING", "DIAGNOSED", "RESOLVED");

    private final AnomalyRepository anomalyRepository;
    private final AnomalyRuleRepository ruleRepository;
    private final CorrelationGroupRepository correlationGroupRepository;
    private final ServiceNodeRepository serviceNodeRepository;

    public AnomalyLifecycleService(
            AnomalyRepository anomalyRepository,
            AnomalyRuleRepository ruleRepository,
            CorrelationGroupRepository correlationGroupRepository,
            ServiceNodeRepository serviceNodeRepository
    ) {
        this.anomalyRepository = anomalyRepository;
        this.ruleRepository = ruleRepository;
        this.correlationGroupRepository = correlationGroupRepository;
        this.serviceNodeRepository = serviceNodeRepository;
    }

    @Transactional(readOnly = true)
    public List<Anomaly> listAnomalies(String serviceName, Integer windowMinutes) {
        if (serviceName != null && !serviceName.isBlank()) {
            Instant since = Instant.now().minus(windowMinutes != null ? windowMinutes : 1440, ChronoUnit.MINUTES);
            return anomalyRepository.findByServiceNameAndDetectedAtAfterOrderByDetectedAtDesc(serviceName, since);
        }
        return anomalyRepository.findTop100ByOrderByDetectedAtDesc();
    }

    @Transactional(readOnly = true)
    public Anomaly getById(UUID id) {
        return anomalyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Anomaly not found: " + id));
    }

    @Transactional
    public Anomaly updateStatus(UUID id, String newStatus) {
        String normalized = newStatus == null ? "" : newStatus.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid lifecycle status: " + newStatus);
        }
        Anomaly anomaly = getById(id);
        anomaly.transitionTo(normalized);
        anomalyRepository.save(anomaly);

        if ("RESOLVED".equals(normalized)) {
            List<Anomaly> remaining = anomalyRepository.findByServiceNameAndLifecycleStatusNot(anomaly.getServiceName(), "RESOLVED");
            if (remaining.isEmpty()) {
                serviceNodeRepository.findByServiceName(anomaly.getServiceName()).ifPresent(node -> {
                    node.setHealthStatus("HEALTHY");
                    serviceNodeRepository.save(node);
                });
            }
        }
        return anomaly;
    }

    @Transactional(readOnly = true)
    public List<CorrelationGroup> listCorrelationGroups() {
        return correlationGroupRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<AnomalyRule> listRules() {
        return ruleRepository.findAll();
    }

    @Transactional
    public AnomalyRule createRule(String serviceName, String metricName, String ruleType,
                                  double warningThreshold, double criticalThreshold, int windowMinutes, int minSamples) {
        AnomalyRule rule = new AnomalyRule(
                UUID.randomUUID(), serviceName, metricName, ruleType.toUpperCase(),
                warningThreshold, criticalThreshold, windowMinutes, minSamples, true
        );
        return ruleRepository.save(rule);
    }
}
