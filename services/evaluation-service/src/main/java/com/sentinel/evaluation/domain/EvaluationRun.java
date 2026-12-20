package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluation_runs")
public class EvaluationRun {

    @Id
    private UUID id;

    @Column(name = "dataset_id")
    private UUID datasetId;

    @Column(name = "run_mode", nullable = false, length = 16)
    private String runMode;

    @Column(name = "target_model", nullable = false, length = 100)
    private String targetModel;

    @Column(name = "diagnosis_prompt_version", nullable = false, length = 64)
    private String diagnosisPromptVersion;

    @Column
    private Double temperature;

    @Column(name = "tools_enabled", nullable = false)
    private boolean toolsEnabled;

    @Column(nullable = false)
    private int repetitions;

    @Column(name = "judge_model", length = 100)
    private String judgeModel;

    @Column(name = "judge_prompt_version", length = 64)
    private String judgePromptVersion;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "regression_detected", nullable = false)
    private boolean regressionDetected;

    @Column(name = "aggregate_metrics_json")
    private String aggregateMetricsJson;

    @Column(name = "regression_report_json")
    private String regressionReportJson;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected EvaluationRun() {}

    public EvaluationRun(UUID id, UUID datasetId, String runMode, String targetModel, String diagnosisPromptVersion,
                         Double temperature, boolean toolsEnabled, int repetitions, String judgeModel, String judgePromptVersion) {
        this.id = id;
        this.datasetId = datasetId;
        this.runMode = runMode;
        this.targetModel = targetModel;
        this.diagnosisPromptVersion = diagnosisPromptVersion;
        this.temperature = temperature;
        this.toolsEnabled = toolsEnabled;
        this.repetitions = Math.max(1, repetitions);
        this.judgeModel = judgeModel;
        this.judgePromptVersion = judgePromptVersion;
        this.status = "PENDING";
        this.regressionDetected = false;
        this.startedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getDatasetId() { return datasetId; }
    public String getRunMode() { return runMode; }
    public String getTargetModel() { return targetModel; }
    public String getDiagnosisPromptVersion() { return diagnosisPromptVersion; }
    public Double getTemperature() { return temperature; }
    public boolean isToolsEnabled() { return toolsEnabled; }
    public int getRepetitions() { return repetitions; }
    public String getJudgeModel() { return judgeModel; }
    public String getJudgePromptVersion() { return judgePromptVersion; }
    public String getStatus() { return status; }
    public boolean isRegressionDetected() { return regressionDetected; }
    public String getAggregateMetricsJson() { return aggregateMetricsJson; }
    public String getRegressionReportJson() { return regressionReportJson; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }

    public void markRunning() { this.status = "RUNNING"; }
    public void markFailed(String reason) {
        this.status = "FAILED";
        this.regressionReportJson = reason;
        this.completedAt = Instant.now();
    }
    public void complete(String aggregateJson, boolean regression, String regressionJson) {
        this.status = "COMPLETED";
        this.aggregateMetricsJson = aggregateJson;
        this.regressionDetected = regression;
        this.regressionReportJson = regressionJson;
        this.completedAt = Instant.now();
    }
}
