package com.sentinel.diagnosis.service;

import com.sentinel.diagnosis.domain.Diagnosis;
import com.sentinel.diagnosis.repository.DiagnosisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Controlled, read-only Spring AI @Tool callbacks.
 * Validates all parameters strictly and queries bounded REST APIs or local diagnosis history.
 * Never allows direct database queries or arbitrary code execution.
 */
@Component
public class DiagnosisTools {

    private static final Logger log = LoggerFactory.getLogger(DiagnosisTools.class);
    private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("^[a-zA-Z0-9._-]{1,128}$");

    private final RestClient telemetryClient;
    private final RestClient observabilityClient;
    private final DiagnosisRepository diagnosisRepository;

    public DiagnosisTools(
            @Value("${sentinel.clients.telemetry-url:http://localhost:8081}") String telemetryUrl,
            @Value("${sentinel.clients.observability-url:http://localhost:8082}") String observabilityUrl,
            DiagnosisRepository diagnosisRepository
    ) {
        this.telemetryClient = RestClient.builder().baseUrl(telemetryUrl).build();
        this.observabilityClient = RestClient.builder().baseUrl(observabilityUrl).build();
        this.diagnosisRepository = diagnosisRepository;
    }

    @Tool(description = "Fetch recent numeric metrics for a specific service within a bounded time window in minutes (1 to 120).")
    public String getServiceMetrics(
            @ToolParam(description = "Exact microservice name, e.g. payment-service") String serviceName,
            @ToolParam(description = "Lookback window in minutes, between 1 and 120") int windowMinutes
    ) {
        validateServiceName(serviceName);
        int bounded = Math.max(1, Math.min(windowMinutes, 120));
        Instant from = Instant.now().minus(bounded, ChronoUnit.MINUTES);
        return safeGet(telemetryClient, "/api/v1/telemetry/metrics?serviceName={svc}&from={from}&size=50", serviceName, from.toString());
    }

    @Tool(description = "Fetch recent ERROR and WARN logs for a specific service within a bounded time window in minutes (1 to 120).")
    public String getRecentLogs(
            @ToolParam(description = "Exact microservice name") String serviceName,
            @ToolParam(description = "Lookback window in minutes, between 1 and 120") int windowMinutes
    ) {
        validateServiceName(serviceName);
        int bounded = Math.max(1, Math.min(windowMinutes, 120));
        Instant from = Instant.now().minus(bounded, ChronoUnit.MINUTES);
        return safeGet(telemetryClient, "/api/v1/telemetry/logs?serviceName={svc}&from={from}&size=30", serviceName, from.toString());
    }

    @Tool(description = "Fetch upstream and downstream service dependency edges for a specific service.")
    public String getServiceDependencies(
            @ToolParam(description = "Exact microservice name") String serviceName
    ) {
        validateServiceName(serviceName);
        return safeGet(observabilityClient, "/api/v1/services/{svc}/dependencies", serviceName);
    }

    @Tool(description = "Fetch recent deployments for a specific service within the last 24 hours.")
    public String getRecentDeployments(
            @ToolParam(description = "Exact microservice name") String serviceName
    ) {
        validateServiceName(serviceName);
        return safeGet(telemetryClient, "/api/v1/telemetry/deployments?serviceName={svc}&windowHours=24", serviceName);
    }

    @Tool(description = "Fetch recent anomalies detected for a specific service within the last 60 minutes.")
    public String getRelatedAnomalies(
            @ToolParam(description = "Exact microservice name") String serviceName
    ) {
        validateServiceName(serviceName);
        return safeGet(observabilityClient, "/api/v1/anomalies?serviceName={svc}&windowMinutes=60", serviceName);
    }

    @Tool(description = "Fetch up to 5 historical completed root-cause diagnoses for a specific service.")
    public List<Map<String, Object>> getHistoricalDiagnoses(
            @ToolParam(description = "Exact microservice name") String serviceName
    ) {
        validateServiceName(serviceName);
        List<Diagnosis> history = diagnosisRepository.findTop5ByPrimaryServiceAndStatusOrderByCreatedAtDesc(serviceName, "COMPLETED");
        return history.stream()
                .map(d -> Map.<String, Object>of(
                        "diagnosisId", d.getId().toString(),
                        "summary", d.getSummary(),
                        "severity", d.getSeverity(),
                        "createdAt", d.getCreatedAt().toString()
                ))
                .toList();
    }

    static void validateServiceName(String serviceName) {
        if (serviceName == null || !SAFE_SERVICE_NAME.matcher(serviceName).matches()) {
            throw new IllegalArgumentException("Invalid serviceName parameter: " + serviceName);
        }
    }

    private String safeGet(RestClient client, String uriTemplate, Object... uriVars) {
        try {
            String body = client.get().uri(uriTemplate, uriVars).retrieve().body(String.class);
            return body != null ? body : "[]";
        } catch (Exception ex) {
            log.warn("Tool call failed for uri={}: {}", uriTemplate, ex.getMessage());
            return "{\"error\":\"downstream_unavailable\",\"message\":\"" + ex.getMessage() + "\"}";
        }
    }
}
