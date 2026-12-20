package com.sentinel.diagnosis.controller;

import com.sentinel.diagnosis.domain.Diagnosis;
import com.sentinel.diagnosis.domain.PromptVersion;
import com.sentinel.diagnosis.dto.DiagnosisDtos.*;
import com.sentinel.diagnosis.repository.DiagnosisRepository;
import com.sentinel.diagnosis.repository.PromptVersionRepository;
import com.sentinel.diagnosis.service.AiDiagnosisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class DiagnosisController {

    private final AiDiagnosisService diagnosisService;
    private final DiagnosisRepository diagnosisRepository;
    private final PromptVersionRepository promptVersionRepository;

    public DiagnosisController(
            AiDiagnosisService diagnosisService,
            DiagnosisRepository diagnosisRepository,
            PromptVersionRepository promptVersionRepository
    ) {
        this.diagnosisService = diagnosisService;
        this.diagnosisRepository = diagnosisRepository;
        this.promptVersionRepository = promptVersionRepository;
    }

    @GetMapping("/api/v1/diagnoses")
    public List<Diagnosis> listDiagnoses() {
        return diagnosisService.listRecentDiagnoses();
    }

    @GetMapping("/api/v1/diagnoses/{id}")
    public DiagnosisDetailResponse getDiagnosis(@PathVariable UUID id) {
        return diagnosisService.getDiagnosisDetail(id);
    }

    @GetMapping("/api/v1/diagnoses/by-anomaly/{anomalyId}")
    public List<Diagnosis> getByAnomaly(@PathVariable UUID anomalyId) {
        return diagnosisRepository.findByAnomalyId(anomalyId);
    }

    @PostMapping("/api/v1/diagnoses/scenario")
    public ResponseEntity<DiagnosisDetailResponse> diagnoseScenarioPublic(@Valid @RequestBody ScenarioDiagnosisRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(diagnosisService.diagnoseScenario(req));
    }

    @PostMapping("/internal/v1/diagnose-scenario")
    public ResponseEntity<DiagnosisDetailResponse> diagnoseScenarioInternal(@Valid @RequestBody ScenarioDiagnosisRequest req) {
        return ResponseEntity.ok(diagnosisService.diagnoseScenario(req));
    }

    @GetMapping("/api/v1/prompts")
    public List<PromptVersion> listPrompts() {
        return promptVersionRepository.findAll();
    }

    @PostMapping("/api/v1/prompts")
    public ResponseEntity<PromptVersion> createPrompt(@Valid @RequestBody CreatePromptRequest req) {
        PromptVersion pv = promptVersionRepository.save(new PromptVersion(
                UUID.randomUUID(), req.promptKey(), req.version(), req.roleType(),
                req.templateText(), req.modelDefaultsJson(), true, req.createdBy()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(pv);
    }
}
