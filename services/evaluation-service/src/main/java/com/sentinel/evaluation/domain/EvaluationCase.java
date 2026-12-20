package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "evaluation_cases")
public class EvaluationCase {

    @Id
    private UUID id;

    @Column(name = "dataset_id", nullable = false)
    private UUID datasetId;

    @Column(name = "scenario_code", nullable = false, unique = true, length = 32)
    private String scenarioCode;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private String description;

    @Column(name = "primary_service", nullable = false, length = 128)
    private String primaryService;

    @Column(name = "input_telemetry_json", nullable = false)
    private String inputTelemetryJson;

    @Column(name = "service_topology_json", nullable = false)
    private String serviceTopologyJson;

    @Column(name = "expected_root_cause", nullable = false)
    private String expectedRootCause;

    @Column(name = "root_cause_aliases_json", nullable = false)
    private String rootCauseAliasesJson;

    @Column(name = "expected_evidence_json", nullable = false)
    private String expectedEvidenceJson;

    @Column(name = "expected_affected_services_json", nullable = false)
    private String expectedAffectedServicesJson;

    @Column(name = "acceptable_recommendations_json", nullable = false)
    private String acceptableRecommendationsJson;

    @Column(name = "metadata_json")
    private String metadataJson;

    protected EvaluationCase() {}

    public EvaluationCase(UUID id, UUID datasetId, String scenarioCode, String title, String description,
                          String primaryService, String inputTelemetryJson, String serviceTopologyJson,
                          String expectedRootCause, String rootCauseAliasesJson, String expectedEvidenceJson,
                          String expectedAffectedServicesJson, String acceptableRecommendationsJson, String metadataJson) {
        this.id = id;
        this.datasetId = datasetId;
        this.scenarioCode = scenarioCode;
        this.title = title;
        this.description = description;
        this.primaryService = primaryService;
        this.inputTelemetryJson = inputTelemetryJson;
        this.serviceTopologyJson = serviceTopologyJson;
        this.expectedRootCause = expectedRootCause;
        this.rootCauseAliasesJson = rootCauseAliasesJson;
        this.expectedEvidenceJson = expectedEvidenceJson;
        this.expectedAffectedServicesJson = expectedAffectedServicesJson;
        this.acceptableRecommendationsJson = acceptableRecommendationsJson;
        this.metadataJson = metadataJson;
    }

    public UUID getId() { return id; }
    public UUID getDatasetId() { return datasetId; }
    public String getScenarioCode() { return scenarioCode; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPrimaryService() { return primaryService; }
    public String getInputTelemetryJson() { return inputTelemetryJson; }
    public String getServiceTopologyJson() { return serviceTopologyJson; }
    public String getExpectedRootCause() { return expectedRootCause; }
    public String getRootCauseAliasesJson() { return rootCauseAliasesJson; }
    public String getExpectedEvidenceJson() { return expectedEvidenceJson; }
    public String getExpectedAffectedServicesJson() { return expectedAffectedServicesJson; }
    public String getAcceptableRecommendationsJson() { return acceptableRecommendationsJson; }
    public String getMetadataJson() { return metadataJson; }
}
