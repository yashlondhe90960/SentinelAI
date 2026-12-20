package com.sentinel.observability.detection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.AnomalyCorrelatedPayload;
import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.CorrelationGroup;
import com.sentinel.observability.domain.ServiceDependency;
import com.sentinel.observability.repository.AnomalyRepository;
import com.sentinel.observability.repository.CorrelationGroupRepository;
import com.sentinel.observability.repository.ServiceDependencyRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Evidence-scored cross-service anomaly correlator.
 * Never asserts causality from temporal proximity alone: requires structural topology path
 * and/or shared traceId/correlationId evidence (score >= 0.50).
 */
@Service
public class CrossServiceCorrelator {

    public static final double MIN_CORRELATION_SCORE = 0.50;
    private static final int WINDOW_MINUTES = 3;
    private static final String PRODUCER = "observability-service";

    private final AnomalyRepository anomalyRepository;
    private final ServiceDependencyRepository dependencyRepository;
    private final CorrelationGroupRepository correlationGroupRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public CrossServiceCorrelator(
            AnomalyRepository anomalyRepository,
            ServiceDependencyRepository dependencyRepository,
            CorrelationGroupRepository correlationGroupRepository,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper
    ) {
        this.anomalyRepository = anomalyRepository;
        this.dependencyRepository = dependencyRepository;
        this.correlationGroupRepository = correlationGroupRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Optional<CorrelationGroup> correlate(Anomaly current) {
        Instant windowStart = current.getDetectedAt().minus(WINDOW_MINUTES, ChronoUnit.MINUTES);
        List<Anomaly> recent = anomalyRepository.findByDetectedAtAfterOrderByDetectedAtDesc(windowStart).stream()
                .filter(a -> !a.getId().equals(current.getId()))
                .filter(a -> !"RESOLVED".equals(a.getLifecycleStatus()))
                .toList();

        if (recent.isEmpty()) {
            return Optional.empty();
        }

        List<ServiceDependency> allEdges = dependencyRepository.findAll();
        Map<String, Set<String>> downstreamMap = new HashMap<>();
        for (ServiceDependency edge : allEdges) {
            downstreamMap.computeIfAbsent(edge.getSourceService().getServiceName(), k -> new HashSet<>())
                    .add(edge.getTargetService().getServiceName());
        }

        List<Anomaly> correlated = new ArrayList<>();
        double bestScore = 0.0;
        List<String> reasons = new ArrayList<>();

        for (Anomaly candidate : recent) {
            double score = 0.0;
            List<String> pairReasons = new ArrayList<>();

            boolean sharedTrace = current.getTraceId() != null && current.getTraceId().equals(candidate.getTraceId());
            boolean sharedCorr = current.getCorrelationId() != null && current.getCorrelationId().equals(candidate.getCorrelationId());
            if (sharedTrace || sharedCorr) {
                score += 0.50;
                pairReasons.add(sharedTrace ? "shared traceId=" + current.getTraceId() : "shared correlationId=" + current.getCorrelationId());
            }

            boolean connected = isConnectedWithinTwoHops(downstreamMap, current.getServiceName(), candidate.getServiceName())
                    || isConnectedWithinTwoHops(downstreamMap, candidate.getServiceName(), current.getServiceName());
            if (connected) {
                score += 0.35;
                pairReasons.add("topology path between " + current.getServiceName() + " and " + candidate.getServiceName());
            }

            if (connected && !current.getServiceName().equals(candidate.getServiceName())) {
                // Directional temporal consistency: downstream fails before or concurrently with upstream
                boolean currentCallsCandidate = isConnectedWithinTwoHops(downstreamMap, current.getServiceName(), candidate.getServiceName());
                boolean candidateCallsCurrent = isConnectedWithinTwoHops(downstreamMap, candidate.getServiceName(), current.getServiceName());
                if ((currentCallsCandidate && !candidate.getDetectedAt().isAfter(current.getDetectedAt().plusSeconds(10)))
                        || (candidateCallsCurrent && !current.getDetectedAt().isAfter(candidate.getDetectedAt().plusSeconds(10)))) {
                    score += 0.15;
                    pairReasons.add("directional failure timing consistent with dependency graph");
                }
            }

            if (score >= MIN_CORRELATION_SCORE) {
                correlated.add(candidate);
                bestScore = Math.max(bestScore, Math.min(1.0, score));
                reasons.addAll(pairReasons);
            }
        }

        if (correlated.isEmpty()) {
            return Optional.empty();
        }

        List<Anomaly> groupMembers = new ArrayList<>(correlated);
        groupMembers.add(current);

        Set<String> affectedServices = new LinkedHashSet<>();
        groupMembers.forEach(a -> affectedServices.add(a.getServiceName()));
        String candidateRoot = determineCandidateRoot(affectedServices, downstreamMap, current.getServiceName());
        String rationale = String.join("; ", new LinkedHashSet<>(reasons));

        CorrelationGroup group = new CorrelationGroup(
                UUID.randomUUID(),
                current.getTraceId() != null ? current.getTraceId() : current.getId().toString(),
                candidateRoot,
                toJson(new ArrayList<>(affectedServices)),
                bestScore,
                rationale,
                windowStart,
                current.getDetectedAt()
        );
        correlationGroupRepository.save(group);

        for (Anomaly member : groupMembers) {
            member.setCorrelationGroupId(group.getId());
            anomalyRepository.save(member);
        }

        AnomalyCorrelatedPayload payload = new AnomalyCorrelatedPayload(
                group.getId(),
                current.getId(),
                candidateRoot,
                current.getEnvironment(),
                groupMembers.stream().map(Anomaly::getId).toList(),
                new ArrayList<>(affectedServices),
                bestScore,
                rationale,
                windowStart,
                current.getDetectedAt()
        );
        EventEnvelope<AnomalyCorrelatedPayload> envelope = EventEnvelope.of(
                SentinelTopics.ANOMALY_CORRELATED,
                current.getCorrelationId() != null ? current.getCorrelationId() : group.getId().toString(),
                PRODUCER,
                payload
        );
        kafkaTemplate.send(SentinelTopics.ANOMALY_CORRELATED, candidateRoot, envelope);
        return Optional.of(group);
    }

    private boolean isConnectedWithinTwoHops(Map<String, Set<String>> graph, String from, String to) {
        if (from.equals(to)) return false;
        Set<String> hop1 = graph.getOrDefault(from, Set.of());
        if (hop1.contains(to)) return true;
        for (String mid : hop1) {
            if (graph.getOrDefault(mid, Set.of()).contains(to)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Picks the deepest affected downstream service (one that has no affected downstream dependencies)
     * as the candidate root cause service.
     */
    private String determineCandidateRoot(Set<String> affected, Map<String, Set<String>> downstreamMap, String fallback) {
        for (String svc : affected) {
            Set<String> deps = downstreamMap.getOrDefault(svc, Set.of());
            boolean hasAffectedDownstream = deps.stream().anyMatch(affected::contains);
            if (!hasAffectedDownstream) {
                return svc;
            }
        }
        return fallback;
    }

    private String toJson(List<String> items) {
        try {
            return objectMapper.writeValueAsString(items);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
