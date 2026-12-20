package com.sentinel.evaluation.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.evaluation.domain.*;
import com.sentinel.evaluation.dto.EvaluationDtos.*;
import com.sentinel.evaluation.repository.*;
import com.sentinel.evaluation.service.EvaluationPipelineService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class EvaluationController {

    private final EvaluationDatasetRepository datasetRepository;
    private final EvaluationCaseRepository caseRepository;
    private final EvaluationRunRepository runRepository;
    private final EvaluationResultRepository resultRepository;
    private final ModelPricingRepository pricingRepository;
    private final EvaluationPipelineService pipelineService;
    private final ObjectMapper objectMapper;

    public EvaluationController(
            EvaluationDatasetRepository datasetRepository,
            EvaluationCaseRepository caseRepository,
            EvaluationRunRepository runRepository,
            EvaluationResultRepository resultRepository,
            ModelPricingRepository pricingRepository,
            EvaluationPipelineService pipelineService,
            ObjectMapper objectMapper
    ) {
        this.datasetRepository = datasetRepository;
        this.caseRepository = caseRepository;
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.pricingRepository = pricingRepository;
        this.pipelineService = pipelineService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/datasets")
    public List<EvaluationDataset> listDatasets() {
        return datasetRepository.findAll();
    }

    @PostMapping("/datasets")
    public ResponseEntity<EvaluationDataset> createDataset(@Valid @RequestBody CreateDatasetRequest req) {
        EvaluationDataset ds = datasetRepository.save(new EvaluationDataset(
                UUID.randomUUID(), req.name(), req.version(), req.description(), req.createdBy()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ds);
    }

    @GetMapping("/datasets/{datasetId}/cases")
    public List<EvaluationCase> listCases(@PathVariable UUID datasetId) {
        return caseRepository.findByDatasetIdOrderByScenarioCodeAsc(datasetId);
    }

    @PostMapping("/datasets/{datasetId}/cases")
    public ResponseEntity<EvaluationCase> createCase(@PathVariable UUID datasetId, @Valid @RequestBody CreateCaseRequest req) {
        EvaluationCase evalCase = caseRepository.save(new EvaluationCase(
                UUID.randomUUID(), datasetId, req.scenarioCode(), req.title(), req.description(),
                req.primaryService(), req.inputTelemetryJson(), req.serviceTopologyJson(),
                req.expectedRootCause(), toJson(req.rootCauseAliases()), toJson(req.expectedEvidence()),
                toJson(req.expectedAffectedServices()), toJson(req.acceptableRecommendations()), "{}"
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(evalCase);
    }

    @PostMapping("/evaluations/runs")
    public ResponseEntity<EvaluationRun> triggerOfflineRun(@Valid @RequestBody TriggerOfflineRunRequest req) {
        EvaluationRun run = pipelineService.createOfflineRun(req);
        pipelineService.executeOfflineRunAsync(run.getId(), Boolean.TRUE.equals(req.enableLlmJudge()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(run);
    }

    @GetMapping("/evaluations/runs")
    public List<EvaluationRun> listRuns() {
        return runRepository.findTop50ByOrderByStartedAtDesc();
    }

    @GetMapping("/evaluations/runs/{runId}")
    public EvaluationRun getRun(@PathVariable UUID runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));
    }

    @GetMapping("/evaluations/runs/{runId}/results")
    public List<EvaluationResult> getRunResults(@PathVariable UUID runId) {
        return resultRepository.findByRunIdOrderByScenarioCodeAscRepetitionIndexAsc(runId);
    }

    @GetMapping("/evaluations/compare")
    public RunComparisonDto compareRuns(@RequestParam UUID runA, @RequestParam UUID runB) {
        return pipelineService.compareRuns(runA, runB);
    }

    @GetMapping("/evaluations/summary")
    public Map<String, Object> getSummary() {
        return pipelineService.getDashboardSummary();
    }

    @PostMapping("/evaluations/feedback")
    public ResponseEntity<EvaluationFeedback> recordFeedback(@Valid @RequestBody FeedbackRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pipelineService.recordFeedback(req));
    }

    @GetMapping("/evaluations/pricing")
    public List<ModelPricing> listPricing() {
        return pricingRepository.findAll();
    }

    @PutMapping("/evaluations/pricing")
    public ModelPricing updatePricing(@Valid @RequestBody UpdatePricingRequest req) {
        return pipelineService.upsertPricing(req);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
