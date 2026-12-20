package com.sentinel.observability.controller;

import com.sentinel.observability.domain.Anomaly;
import com.sentinel.observability.domain.AnomalyRule;
import com.sentinel.observability.domain.CorrelationGroup;
import com.sentinel.observability.service.AnomalyLifecycleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/anomalies")
public class AnomalyController {

    private final AnomalyLifecycleService lifecycleService;

    public AnomalyController(AnomalyLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    public record UpdateStatusRequest(@NotBlank String status) {}

    public record CreateRuleRequest(
            @NotBlank String serviceName,
            @NotBlank String metricName,
            @NotBlank String ruleType,
            @NotNull Double warningThreshold,
            @NotNull Double criticalThreshold,
            @Min(1) int windowMinutes,
            @Min(1) int minSamples
    ) {}

    @GetMapping
    public List<Anomaly> listAnomalies(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) Integer windowMinutes
    ) {
        return lifecycleService.listAnomalies(serviceName, windowMinutes);
    }

    @GetMapping("/{id}")
    public Anomaly getAnomaly(@PathVariable UUID id) {
        return lifecycleService.getById(id);
    }

    @PatchMapping("/{id}/status")
    public Anomaly updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateStatusRequest req) {
        return lifecycleService.updateStatus(id, req.status());
    }

    @GetMapping("/correlations")
    public List<CorrelationGroup> listCorrelations() {
        return lifecycleService.listCorrelationGroups();
    }

    @GetMapping("/rules")
    public List<AnomalyRule> listRules() {
        return lifecycleService.listRules();
    }

    @PostMapping("/rules")
    public ResponseEntity<AnomalyRule> createRule(@Valid @RequestBody CreateRuleRequest req) {
        AnomalyRule created = lifecycleService.createRule(
                req.serviceName(), req.metricName(), req.ruleType(),
                req.warningThreshold(), req.criticalThreshold(), req.windowMinutes(), req.minSamples()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
