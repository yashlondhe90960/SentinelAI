package com.sentinel.simulator;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * CLI Telemetry Simulator that sends realistic distributed telemetry through Sentinel AI's HTTP APIs.
 * Usage: java -cp ... com.sentinel.simulator.TelemetrySimulatorApp --scenario=cascading-failure --ticks=10 --seed=42
 */
public class TelemetrySimulatorApp {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void main(String[] args) throws Exception {
        String baseUrl = arg(args, "--base-url", "http://localhost:8080");
        String scenario = arg(args, "--scenario", "normal");
        String environment = arg(args, "--env", "prod");
        String serviceToken = arg(args, "--service-token", System.getenv().getOrDefault("INTERNAL_SERVICE_TOKEN", "sentinel-internal-service-dev-token-change-in-prod"));
        long seed = Long.parseLong(arg(args, "--seed", "42"));
        int ticks = Integer.parseInt(arg(args, "--ticks", "5"));
        long intervalMs = Long.parseLong(arg(args, "--interval-ms", "500"));

        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        registerDefaultTopology(client, baseUrl, serviceToken);

        ScenarioGenerator generator = new ScenarioGenerator(seed);
        System.out.printf("Running scenario='%s' for %d ticks (seed=%d) against %s%n", scenario, ticks, seed, baseUrl);

        for (int i = 0; i < ticks; i++) {
            ScenarioGenerator.SimulatedBatch batch = generator.generateTick(scenario, environment, Instant.now());
            if (!batch.logs().isEmpty()) {
                postJson(client, baseUrl + "/api/v1/telemetry/logs/batch", Map.of("items", batch.logs()), serviceToken);
            }
            if (!batch.metrics().isEmpty()) {
                postJson(client, baseUrl + "/api/v1/telemetry/metrics/batch", Map.of("items", batch.metrics()), serviceToken);
            }
            if (!batch.traces().isEmpty()) {
                postJson(client, baseUrl + "/api/v1/telemetry/traces/batch", Map.of("items", batch.traces()), serviceToken);
            }
            if (intervalMs > 0 && i + 1 < ticks) {
                Thread.sleep(intervalMs);
            }
        }
        System.out.println("Simulation completed.");
    }

    private static void registerDefaultTopology(HttpClient client, String baseUrl, String token) {
        List<Map<String, String>> edges = List.of(
                Map.of("sourceService", "api-gateway", "targetService", "order-service", "dependencyType", "SYNC_HTTP"),
                Map.of("sourceService", "order-service", "targetService", "payment-service", "dependencyType", "SYNC_HTTP"),
                Map.of("sourceService", "order-service", "targetService", "inventory-service", "dependencyType", "SYNC_HTTP"),
                Map.of("sourceService", "order-service", "targetService", "notification-service", "dependencyType", "ASYNC_KAFKA")
        );
        for (Map<String, String> edge : edges) {
            try {
                postJson(client, baseUrl + "/api/v1/services/dependencies", edge, token);
            } catch (Exception ignored) {
                // Dependency may already exist
            }
        }
    }

    private static void postJson(HttpClient client, String url, Object body, String token) throws Exception {
        String json = MAPPER.writeValueAsString(body);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header("X-Sentinel-Service-Token", token)
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400 && resp.statusCode() != 400) {
            System.err.printf("WARN %s -> HTTP %d: %s%n", url, resp.statusCode(), resp.body());
        }
    }

    private static String arg(String[] args, String prefix, String defaultValue) {
        for (String a : args) {
            if (a.startsWith(prefix + "=")) {
                return a.substring(prefix.length() + 1);
            }
        }
        return defaultValue;
    }
}
