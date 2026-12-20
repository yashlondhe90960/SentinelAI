package com.sentinel.evaluation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.DiagnosisCompletedPayload;
import com.sentinel.contracts.events.EvaluationCompletedPayload;
import com.sentinel.evaluation.domain.*;
import com.sentinel.evaluation.dto.EvaluationDtos.*;
import com.sentinel.evaluation.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.*;

@Service
public class EvaluationPipelineService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationPipelineService.class);
    private static final String PRODUCER = "evaluation-service";

    private final EvaluationDatasetRepository datasetRepository;
    private final EvaluationCaseRepository caseRepository;
    private final EvaluationRunRepository runRepository;
    private final EvaluationResultRepository resultRepository;
    private final EvaluationFeedbackRepository feedbackRepository;
    private final ModelPricingRepository pricingRepository;
    private final DeterministicEvaluatorService deterministicEvaluator;
    private final LlmJudgeService llmJudgeService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final RestClient diagnosisClient;
    private final boolean onlineLlmJudgeEnabled;

    public EvaluationPipelineService(
            EvaluationDatasetRepository datasetRepository,
            EvaluationCaseRepository caseRepository,
            EvaluationRunRepository runRepository,
            EvaluationResultRepository resultRepository,
            EvaluationFeedbackRepository feedbackRepository,
            ModelPricingRepository pricingRepository,
            DeterministicEvaluatorService deterministicEvaluator,
            LlmJudgeService llmJudgeService,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${sentinel.clients.diagnosis-url:http://localhost:8083}") String diagnosisUrl,
            @Value("${sentinel.eval.online-llm-judge-enabled:false}") boolean onlineLlmJudgeEnabled
    ) {
        this.datasetRepository = datasetRepository;
        this.caseRepository = caseRepository;
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.feedbackRepository = feedbackRepository;
        this.pricingRepository = pricingRepository;
        this.deterministicEvaluator = deterministicEvaluator;
        this.llmJudgeService = llmJudgeService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.diagnosisClient = RestClient.builder().baseUrl(diagnosisUrl).build();
        this.onlineLlmJudgeEnabled = onlineLlmJudgeEnabled;
    }

    /**
     * Online Evaluation Pipeline: triggered asynchronously via Kafka diagnosis.completed.
     * Ground truth is unavailable online -> rootCauseAccuracy and affectedServicesF1 remain null.
     */
    @Transactional
    public EvaluationResult evaluateOnline(DiagnosisCompletedPayload payload, String correlationId) {
        List<DiagnosisCandidate.HypothesisCandidate> hyps = payload.rootCauseHypotheses() == null ? List.of() :
                payload.rootCauseHypotheses().stream()
                        .map(h -> new DiagnosisCandidate.HypothesisCandidate(h.cause(), h.confidence(), h.evidence()))
                        .toList();

        DiagnosisCandidate candidate = new DiagnosisCandidate(
                payload.diagnosisId(), payload.status(), payload.summary(), payload.severity(),
                hyps, payload.affectedServices(), payload.recommendedInvestigations(),
                payload.missingEvidence(), payload.limitations(), payload.modelName(),
                payload.promptVersion(), payload.inputTokens(), payload.outputTokens(), payload.latencyMs()
        );

        String telemetryRaw = toJson(payload.suppliedTelemetrySnapshot());
        DeterministicScores det = deterministicEvaluator.evaluate(candidate, telemetryRaw, Set.of(), null);
        Optional<JudgeOutputDto> judge = onlineLlmJudgeEnabled
                ? llmJudgeService.evaluateQualitatively(candidate, telemetryRaw, null)
                : Optional.empty();

        EvaluationRun onlineRun = new EvaluationRun(
                UUID.randomUUID(), null, "ONLINE",
                payload.modelName() != null ? payload.modelName() : "unknown",
                payload.promptVersion() != null ? payload.promptVersion() : "unknown",
                payload.temperature(), true, 1,
                judge.isPresent() ? llmJudgeService.getJudgeModelName() : null,
                judge.isPresent() ? LlmJudgeService.JUDGE_PROMPT_VERSION : null
        );
        boolean onlineFlagged = !det.schemaValid() || det.hallucinationCount() > 0 || det.evidenceGroundingScore() < 0.75;
        onlineRun.complete(
                toJson(Map.of(
                        "schemaValidityRate", det.schemaValid() ? 1.0 : 0.0,
                        "avgGroundingScore", det.evidenceGroundingScore(),
                        "hallucinationRate", det.hallucinationCount() > 0 ? 1.0 : 0.0,
                        "avgCompletenessScore", det.completenessScore()
                )),
                onlineFlagged,
                toJson(det.issues())
        );
        runRepository.save(onlineRun);

        EvaluationResult result = persistResult(onlineRun.getId(), null, payload.diagnosisId(), "ONLINE", 1, candidate, det, judge);

        Double judgeOverall = judge.map(j -> (j.relevance() + j.reasoning() + j.recommendationQuality() + j.clarity()) / 4.0).orElse(null);
        EvaluationCompletedPayload eventPayload = new EvaluationCompletedPayload(
                result.getId(), onlineRun.getId(), "ONLINE", payload.diagnosisId(),
                det.schemaValid(), det.evidenceGroundingScore(), det.hallucinationCount(),
                null, det.completenessScore(), judgeOverall, false
        );
        kafkaTemplate.send(
                SentinelTopics.EVALUATION_COMPLETED,
                result.getId().toString(),
                EventEnvelope.of(SentinelTopics.EVALUATION_COMPLETED, correlationId, PRODUCER, eventPayload)
        );
        return result;
    }

    @Transactional
    public EvaluationRun createOfflineRun(TriggerOfflineRunRequest req) {
        datasetRepository.findById(req.datasetId())
                .orElseThrow(() -> new IllegalArgumentException("Dataset not found: " + req.datasetId()));
        boolean useJudge = Boolean.TRUE.equals(req.enableLlmJudge());
        EvaluationRun run = new EvaluationRun(
                UUID.randomUUID(), req.datasetId(), "OFFLINE", req.targetModel(), req.diagnosisPromptVersion(),
                req.temperature() != null ? req.temperature() : 0.2,
                Boolean.TRUE.equals(req.toolsEnabled()),
                req.repetitions() != null ? req.repetitions() : 1,
                useJudge ? llmJudgeService.getJudgeModelName() : null,
                useJudge ? LlmJudgeService.JUDGE_PROMPT_VERSION : null
        );
        return runRepository.save(run);
    }

    @Async
    public void executeOfflineRunAsync(UUID runId, boolean enableLlmJudge) {
        EvaluationRun run = runRepository.findById(runId).orElseThrow();
        run.markRunning();
        runRepository.save(run);

        try {
            List<EvaluationCase> cases = caseRepository.findByDatasetIdOrderByScenarioCodeAsc(run.getDatasetId());
            List<EvaluationResult> allResults = new ArrayList<>();

            for (EvaluationCase c : cases) {
                Map<String, Object> telemetryMap = fromJsonMap(c.getInputTelemetryJson());
                List<String> expectedAffected = fromJsonList(c.getExpectedAffectedServicesJson());
                GroundTruthContext gt = new GroundTruthContext(
                        c.getExpectedRootCause(),
                        fromJsonList(c.getRootCauseAliasesJson()),
                        fromJsonList(c.getExpectedEvidenceJson()),
                        expectedAffected,
                        fromJsonList(c.getAcceptableRecommendationsJson())
                );

                for (int rep = 1; rep <= run.getRepetitions(); rep++) {
                    DiagnosisCandidate candidate = callDiagnosisScenario(c, telemetryMap, run);
                    DeterministicScores det = deterministicEvaluator.evaluate(
                            candidate, c.getInputTelemetryJson() + " " + c.getServiceTopologyJson(),
                            new HashSet<>(expectedAffected), gt
                    );
                    Optional<JudgeOutputDto> judge = enableLlmJudge
                            ? llmJudgeService.evaluateQualitatively(candidate, c.getInputTelemetryJson(), c.getExpectedRootCause())
                            : Optional.empty();
                    allResults.add(persistResult(run.getId(), c.getId(), candidate.diagnosisId(), c.getScenarioCode(), rep, candidate, det, judge));
                }
            }

            Map<String, Double> aggregates = computeAggregates(allResults);
            List<String> regressions = detectRegressions(aggregates);
            run.complete(toJson(aggregates), !regressions.isEmpty(), toJson(regressions));
            runRepository.save(run);
        } catch (Exception ex) {
            log.error("Offline evaluation run {} failed: {}", runId, ex.getMessage());
            run.markFailed(ex.getMessage());
            runRepository.save(run);
        }
    }

    public Map<String, Double> computeAggregates(List<EvaluationResult> results) {
        if (results.isEmpty()) return Map.of();
        double schemaRate = results.stream().filter(EvaluationResult::isSchemaValid).count() / (double) results.size();
        double avgGrounding = results.stream().mapToDouble(EvaluationResult::getEvidenceGroundingScore).average().orElse(0.0);
        double avgCompleteness = results.stream().mapToDouble(EvaluationResult::getCompletenessScore).average().orElse(0.0);
        double hallucinationRate = results.stream().filter(r -> r.getHallucinationCount() > 0).count() / (double) results.size();
        double avgLatency = results.stream().mapToLong(EvaluationResult::getLatencyMs).average().orElse(0.0);

        Map<String, Double> agg = new LinkedHashMap<>();
        agg.put("totalCases", (double) results.size());
        agg.put("schemaValidityRate", round4(schemaRate));
        agg.put("avgGroundingScore", round4(avgGrounding));
        agg.put("avgCompletenessScore", round4(avgCompleteness));
        agg.put("hallucinationRate", round4(hallucinationRate));
        agg.put("avgLatencyMs", round4(avgLatency));

        results.stream().map(EvaluationResult::getRootCauseAccuracy).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).average()
                .ifPresent(v -> agg.put("avgRootCauseAccuracy", round4(v)));
        results.stream().map(EvaluationResult::getAffectedServicesF1).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).average()
                .ifPresent(v -> agg.put("avgAffectedServicesF1", round4(v)));
        results.stream().map(EvaluationResult::getJudgeRelevance).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).average()
                .ifPresent(v -> agg.put("avgJudgeRelevance", round4(v)));
        return agg;
    }

    public List<String> detectRegressions(Map<String, Double> agg) {
        List<String> flags = new ArrayList<>();
        if (agg.getOrDefault("schemaValidityRate", 1.0) < 0.95) {
            flags.add("Schema validity below 95% threshold");
        }
        if (agg.getOrDefault("avgGroundingScore", 1.0) < 0.75) {
            flags.add("Average evidence grounding below 0.75 threshold");
        }
        if (agg.getOrDefault("hallucinationRate", 0.0) > 0.15) {
            flags.add("Hallucination rate exceeded 15% threshold");
        }
        if (agg.containsKey("avgRootCauseAccuracy") && agg.get("avgRootCauseAccuracy") < 0.70) {
            flags.add("Root cause accuracy below 0.70 threshold");
        }
        return flags;
    }

    @Transactional(readOnly = true)
    public RunComparisonDto compareRuns(UUID runAId, UUID runBId) {
        EvaluationRun a = runRepository.findById(runAId).orElseThrow(() -> new IllegalArgumentException("Run not found: " + runAId));
        EvaluationRun b = runRepository.findById(runBId).orElseThrow(() -> new IllegalArgumentException("Run not found: " + runBId));
        Map<String, Double> mA = parseDoubleMap(a.getAggregateMetricsJson());
        Map<String, Double> mB = parseDoubleMap(b.getAggregateMetricsJson());
        Map<String, Double> deltas = new LinkedHashMap<>();
        Set<String> keys = new LinkedHashSet<>(mA.keySet());
        keys.addAll(mB.keySet());
        for (String k : keys) {
            if (mA.containsKey(k) && mB.containsKey(k)) {
                deltas.put(k, round4(mB.get(k) - mA.get(k)));
            }
        }
        return new RunComparisonDto(a.getId(), b.getId(), a.getTargetModel(), b.getTargetModel(),
                a.getDiagnosisPromptVersion(), b.getDiagnosisPromptVersion(), mA, mB, deltas);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardSummary() {
        List<EvaluationResult> recent = resultRepository.findTop100ByOrderByEvaluatedAtDesc();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalDatasets", datasetRepository.count());
        summary.put("totalRuns", runRepository.count());
        summary.put("recentEvaluations", recent.size());
        summary.put("aggregates", computeAggregates(recent));
        return summary;
    }

    @Transactional
    public EvaluationFeedback recordFeedback(FeedbackRequest req) {
        return feedbackRepository.save(new EvaluationFeedback(
                UUID.randomUUID(), req.evaluationResultId(), req.diagnosisId(), req.reviewerUserId(),
                req.diagnosisAccurate(), req.confirmedRootCause(), req.usefulnessRating(), req.notes()
        ));
    }

    @Transactional
    public ModelPricing upsertPricing(UpdatePricingRequest req) {
        return pricingRepository.findByModelName(req.modelName())
                .map(existing -> {
                    existing.updatePricing(req.inputPricePer1mTokens(), req.outputPricePer1mTokens());
                    return pricingRepository.save(existing);
                })
                .orElseGet(() -> pricingRepository.save(new ModelPricing(
                        UUID.randomUUID(), req.modelName(), req.inputPricePer1mTokens(), req.outputPricePer1mTokens()
                )));
    }

    private DiagnosisCandidate callDiagnosisScenario(EvaluationCase c, Map<String, Object> telemetryMap, EvaluationRun run) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("primaryService", c.getPrimaryService());
        body.put("environment", "eval");
        body.put("rationale", c.getDescription());
        body.put("affectedServices", fromJsonList(c.getExpectedAffectedServicesJson()));
        body.put("telemetryContext", telemetryMap);
        body.put("modelName", run.getTargetModel());
        body.put("promptVersion", run.getDiagnosisPromptVersion());
        body.put("temperature", run.getTemperature());
        body.put("toolsEnabled", run.isToolsEnabled());
        body.put("publishEvent", false);

        return diagnosisClient.post()
                .uri("/internal/v1/diagnose-scenario")
                .body(body)
                .retrieve()
                .body(DiagnosisCandidate.class);
    }

    private EvaluationResult persistResult(UUID runId, UUID caseId, UUID diagnosisId, String scenarioCode, int rep,
                                           DiagnosisCandidate candidate, DeterministicScores det, Optional<JudgeOutputDto> judge) {
        EvaluationResult res = new EvaluationResult(
                UUID.randomUUID(), runId, caseId, diagnosisId, scenarioCode, rep,
                det.schemaValid(), det.rootCauseAccuracy(), det.evidenceGroundingScore(), det.hallucinationCount(),
                det.affectedServicesF1(), det.completenessScore(),
                candidate.latencyMs() != null ? candidate.latencyMs() : 0L,
                candidate.inputTokens(), candidate.outputTokens(), det.estimatedCostUsd(),
                judge.map(JudgeOutputDto::relevance).orElse(null),
                judge.map(JudgeOutputDto::reasoning).orElse(null),
                judge.map(JudgeOutputDto::recommendationQuality).orElse(null),
                judge.map(JudgeOutputDto::clarity).orElse(null),
                judge.map(JudgeOutputDto::evaluationConfidence).orElse(null),
                judge.map(this::toJson).orElse(null),
                toJson(det.issues())
        );
        return resultRepository.save(res);
    }

    private String toJson(Object obj) {
        if (obj == null) return "{}";
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private List<String> fromJsonList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Object> fromJsonMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Map<String, Double> parseDoubleMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
