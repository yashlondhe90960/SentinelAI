package com.sentinel.diagnosis.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "model_executions")
public class ModelExecution {

    @Id
    private UUID id;

    @Column(name = "prompt_version_id")
    private UUID promptVersionId;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column
    private Double temperature;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs;

    @Column(name = "tool_calls_json")
    private String toolCallsJson;

    @Column(name = "raw_response")
    private String rawResponse;

    @Column(name = "execution_status", nullable = false, length = 32)
    private String executionStatus;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    protected ModelExecution() {}

    public ModelExecution(UUID id, UUID promptVersionId, String modelName, Double temperature,
                          Integer inputTokens, Integer outputTokens, long latencyMs,
                          String toolCallsJson, String rawResponse, String executionStatus, String errorMessage) {
        this.id = id;
        this.promptVersionId = promptVersionId;
        this.modelName = modelName;
        this.temperature = temperature;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.latencyMs = latencyMs;
        this.toolCallsJson = toolCallsJson;
        this.rawResponse = rawResponse;
        this.executionStatus = executionStatus;
        this.errorMessage = errorMessage;
        this.executedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPromptVersionId() { return promptVersionId; }
    public String getModelName() { return modelName; }
    public Double getTemperature() { return temperature; }
    public Integer getInputTokens() { return inputTokens; }
    public Integer getOutputTokens() { return outputTokens; }
    public long getLatencyMs() { return latencyMs; }
    public String getToolCallsJson() { return toolCallsJson; }
    public String getRawResponse() { return rawResponse; }
    public String getExecutionStatus() { return executionStatus; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getExecutedAt() { return executedAt; }
}
