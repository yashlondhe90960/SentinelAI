package com.sentinel.simulator;

import java.time.Instant;
import java.util.*;

/**
 * Deterministic scenario generator producing realistic distributed-system logs, metrics, and traces
 * for 5 microservices: api-gateway, order-service, payment-service, inventory-service, notification-service.
 */
public class ScenarioGenerator {

    public static final List<String> SERVICES = List.of(
            "api-gateway",
            "order-service",
            "payment-service",
            "inventory-service",
            "notification-service"
    );

    public record SimulatedBatch(
            List<Map<String, Object>> logs,
            List<Map<String, Object>> metrics,
            List<Map<String, Object>> traces
    ) {}

    private final Random random;

    public ScenarioGenerator(long seed) {
        this.random = new Random(seed);
    }

    public SimulatedBatch generateTick(String scenario, String environment, Instant now) {
        List<Map<String, Object>> logs = new ArrayList<>();
        List<Map<String, Object>> metrics = new ArrayList<>();
        List<Map<String, Object>> traces = new ArrayList<>();

        String traceId = "trace-" + Long.toHexString(random.nextLong() & Long.MAX_VALUE);
        String corrId = "corr-" + Long.toHexString(random.nextLong() & Long.MAX_VALUE);

        switch (scenario.toLowerCase()) {
            case "db-pool-exhaustion" -> {
                metrics.add(metric("payment-service", environment, "db.pool.active_ratio", 0.96 + random.nextDouble() * 0.04, "ratio", corrId, now));
                logs.add(logEntry("payment-service", environment, "ERROR", "HikariPool-1 - Connection is not available, request timed out after 30000ms", traceId, corrId, now));
                traces.add(trace("payment-service", environment, "POST /payments/charge", traceId, "span-pay", "span-ord", 30010L, "TIMEOUT", corrId, now));
                traces.add(trace("order-service", environment, "POST /orders", traceId, "span-ord", "span-gw", 30150L, "ERROR", corrId, now));
            }
            case "redis-timeout" -> {
                metrics.add(metric("order-service", environment, "http.request.duration_ms", 2100 + random.nextDouble() * 400, "ms", corrId, now));
                logs.add(logEntry("order-service", environment, "ERROR", "io.lettuce.core.RedisCommandTimeoutException: Command timed out after 2 second(s)", traceId, corrId, now));
                traces.add(trace("order-service", environment, "GET /orders/session", traceId, "span-ord", "span-gw", 2200L, "TIMEOUT", corrId, now));
            }
            case "payment-latency-spike" -> {
                long dur = 1800L + random.nextInt(1200);
                metrics.add(metric("payment-service", environment, "http.request.duration_ms", dur, "ms", corrId, now));
                traces.add(trace("payment-service", environment, "POST /payments/authorize", traceId, "span-pay", "span-ord", dur, "OK", corrId, now));
                logs.add(logEntry("payment-service", environment, "WARN", "External payment gateway response exceeded 1500ms SLA", traceId, corrId, now));
            }
            case "kafka-consumer-lag" -> {
                metrics.add(metric("notification-service", environment, "kafka.consumer.lag", 3200 + random.nextInt(1500), "messages", corrId, now));
                logs.add(logEntry("notification-service", environment, "WARN", "Consumer group notification-cg lag exceeded threshold on topic order.events", traceId, corrId, now));
            }
            case "elevated-5xx" -> {
                logs.add(logEntry("order-service", environment, "ERROR", "HTTP 500 Internal Server Error: NullPointerException in PricingCalculator", traceId, corrId, now));
                traces.add(trace("order-service", environment, "POST /orders", traceId, "span-ord", "span-gw", 145L, "ERROR", corrId, now));
                traces.add(trace("api-gateway", environment, "POST /api/orders", traceId, "span-gw", null, 160L, "ERROR", corrId, now));
            }
            case "service-unavailable" -> {
                logs.add(logEntry("inventory-service", environment, "FATAL", "Service unavailable: OutOfMemoryError Java heap space", traceId, corrId, now));
                metrics.add(metric("inventory-service", environment, "jvm.memory.used_ratio", 0.98, "ratio", corrId, now));
                traces.add(trace("order-service", environment, "GET /inventory/reserve", traceId, "span-ord", "span-gw", 5005L, "ERROR", corrId, now));
            }
            case "cascading-failure" -> {
                metrics.add(metric("payment-service", environment, "db.pool.active_ratio", 0.99, "ratio", corrId, now));
                logs.add(logEntry("payment-service", environment, "ERROR", "HikariPool-1 exhausted: unable to acquire JDBC connection", traceId, corrId, now));
                traces.add(trace("payment-service", environment, "POST /payments/charge", traceId, "span-pay", "span-ord", 4200L, "TIMEOUT", corrId, now));
                traces.add(trace("order-service", environment, "POST /orders", traceId, "span-ord", "span-gw", 4350L, "ERROR", corrId, now));
                traces.add(trace("api-gateway", environment, "POST /api/orders", traceId, "span-gw", null, 4410L, "ERROR", corrId, now));
                logs.add(logEntry("order-service", environment, "ERROR", "Upstream payment-service call failed with 504 Gateway Timeout", traceId, corrId, now));
            }
            default -> {
                for (String svc : SERVICES) {
                    long dur = 25L + random.nextInt(70);
                    metrics.add(metric(svc, environment, "http.request.duration_ms", dur, "ms", corrId, now));
                    metrics.add(metric(svc, environment, "jvm.memory.used_ratio", 0.35 + random.nextDouble() * 0.2, "ratio", corrId, now));
                    traces.add(trace(svc, environment, "GET /health-flow", traceId, "span-" + svc, null, dur, "OK", corrId, now));
                    logs.add(logEntry(svc, environment, "INFO", "Processed request successfully in " + dur + "ms", traceId, corrId, now));
                }
            }
        }
        return new SimulatedBatch(logs, metrics, traces);
    }

    private Map<String, Object> logEntry(String svc, String env, String level, String msg, String traceId, String corrId, Instant ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", deterministicUuid());
        m.put("timestamp", ts.toString());
        m.put("serviceName", svc);
        m.put("environment", env);
        m.put("logLevel", level);
        m.put("message", msg);
        m.put("traceId", traceId);
        m.put("spanId", "span-" + svc);
        m.put("correlationId", corrId);
        return m;
    }

    private Map<String, Object> metric(String svc, String env, String name, double value, String unit, String corrId, Instant ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", deterministicUuid());
        m.put("timestamp", ts.toString());
        m.put("serviceName", svc);
        m.put("environment", env);
        m.put("metricName", name);
        m.put("metricValue", value);
        m.put("unit", unit);
        m.put("correlationId", corrId);
        return m;
    }

    private Map<String, Object> trace(String svc, String env, String op, String traceId, String spanId, String parentSpanId,
                                      long durationMs, String status, String corrId, Instant ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", deterministicUuid());
        m.put("traceId", traceId);
        m.put("spanId", spanId);
        m.put("parentSpanId", parentSpanId);
        m.put("serviceName", svc);
        m.put("environment", env);
        m.put("operationName", op);
        m.put("startTime", ts.toString());
        m.put("durationMs", durationMs);
        m.put("status", status);
        m.put("correlationId", corrId);
        return m;
    }

    private String deterministicUuid() {
        return new UUID(random.nextLong(), random.nextLong()).toString();
    }
}
