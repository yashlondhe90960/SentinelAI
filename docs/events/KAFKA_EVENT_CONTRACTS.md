# Kafka Event Contracts — Sentinel AI

**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)  
**Broker:** Apache Kafka 3.9.0 (KRaft mode, JSON serialization, shared `sentinel-event-contracts` Java module).

---

## 1. Standard Event Envelope

Every Kafka message across Sentinel AI MUST use the `EventEnvelope<T>` JSON contract:

```json
{
  "eventId": "550e8400-e29b-41d4-a716-446655440000",
  "eventType": "anomaly.correlated",
  "eventVersion": "1.0",
  "timestamp": "2026-12-20T07:30:00.123Z",
  "correlationId": "corr-9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "producer": "observability-service",
  "payload": {}
}
```

| Field | Type | Required | Purpose |
| :--- | :--- | :--- | :--- |
| `eventId` | UUID string | Yes | Globally unique event identifier used for consumer idempotency. |
| `eventType` | String | Yes | Canonical event type matching topic semantics. |
| `eventVersion` | String (`MAJOR.MINOR`) | Yes | Supports backward-compatible schema evolution. |
| `timestamp` | ISO-8601 UTC (`Instant`) | Yes | Event emission time. |
| `correlationId` | String | Yes | End-to-end distributed trace/correlation propagation key. |
| `producer` | String | Yes | Emitting microservice name. |
| `payload` | JSON Object | Yes | Domain-specific payload DTO. |

---

## 2. Topic Catalog

| Topic | Partitions | Partition Key | Producer | Consumer Group(s) | DLT Topic |
| :--- | :---: | :--- | :--- | :--- | :--- |
| `telemetry.ingested` | 3 | `serviceName` | `telemetry-service` | `observability-telemetry-cg` | `telemetry.ingested.dlt` |
| `telemetry.processed` | 3 | `serviceName` | `observability-service` | *(analytics / audit listeners)* | `telemetry.processed.dlt` |
| `anomaly.detected` | 3 | `serviceName` | `observability-service` | `observability-correlator-cg` | `anomaly.detected.dlt` |
| `anomaly.correlated` | 3 | `candidateRootService` | `observability-service` | `ai-diagnosis-cg` | `anomaly.correlated.dlt` |
| `diagnosis.requested` | 3 | `serviceName` | `api` / `evaluation-service` | `ai-diagnosis-cg` | `diagnosis.requested.dlt` |
| `diagnosis.completed` | 3 | `diagnosisId` | `ai-diagnosis-service` | `evaluation-online-cg`, `observability-lifecycle-cg` | `diagnosis.completed.dlt` |
| `evaluation.requested` | 3 | `runId` | `evaluation-service` | `evaluation-runner-cg` | `evaluation.requested.dlt` |
| `evaluation.completed` | 3 | `evaluationResultId` | `evaluation-service` | *(dashboard / alerting listeners)* | `evaluation.completed.dlt` |

---

## 3. Core Payload Contracts (v1.0)

### 3.1 `telemetry.ingested`
```json
{
  "telemetryId": "UUID",
  "telemetryType": "LOG | METRIC | TRACE",
  "serviceName": "payment-service",
  "environment": "prod",
  "eventTimestamp": "2026-12-20T07:29:55Z",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "logLevel": "ERROR",
  "message": "HikariPool-1 - Connection is not available, request timed out after 30000ms",
  "metricName": "db.pool.active_ratio",
  "metricValue": 0.98,
  "unit": "ratio",
  "durationMs": 30012,
  "status": "ERROR",
  "attributes": { "pool": "HikariPool-1" }
}
```

### 3.2 `anomaly.detected`
```json
{
  "anomalyId": "UUID",
  "serviceName": "payment-service",
  "environment": "prod",
  "anomalyType": "STATIC_THRESHOLD | ROLLING_ZSCORE | ERROR_RATE | LATENCY_SPIKE | TRAFFIC_DEV | CONSUMER_LAG",
  "metricName": "db.pool.active_ratio",
  "observedValue": 0.98,
  "baselineValue": 0.35,
  "severity": "CRITICAL",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "detectedAt": "2026-12-20T07:30:00Z"
}
```

### 3.3 `anomaly.correlated`
```json
{
  "correlationGroupId": "UUID",
  "primaryAnomalyId": "UUID",
  "candidateRootService": "payment-service",
  "environment": "prod",
  "anomalyIds": ["UUID-1", "UUID-2"],
  "affectedServices": ["payment-service", "order-service", "api-gateway"],
  "correlationScore": 0.85,
  "correlationRationale": "Shared traceId + directed topology path api-gateway -> order-service -> payment-service within 120s window",
  "windowStart": "2026-12-20T07:28:00Z",
  "windowEnd": "2026-12-20T07:30:00Z"
}
```

### 3.4 `diagnosis.completed`
```json
{
  "diagnosisId": "UUID",
  "anomalyId": "UUID",
  "correlationGroupId": "UUID",
  "primaryService": "payment-service",
  "status": "COMPLETED",
  "modelName": "gemini-2.5-flash",
  "promptVersion": "diagnosis-v1.0.0",
  "temperature": 0.2,
  "latencyMs": 1840,
  "inputTokens": 1420,
  "outputTokens": 385,
  "suppliedTelemetrySnapshot": {},
  "diagnosis": {
    "summary": "...",
    "rootCauseHypotheses": [],
    "affectedServices": [],
    "recommendedInvestigations": [],
    "missingEvidence": [],
    "limitations": [],
    "severity": "CRITICAL"
  }
}
```

### 3.5 `evaluation.completed`
```json
{
  "evaluationResultId": "UUID",
  "runId": "UUID",
  "runMode": "ONLINE | OFFLINE",
  "diagnosisId": "UUID",
  "schemaValid": true,
  "evidenceGroundingScore": 0.92,
  "hallucinationCount": 0,
  "rootCauseAccuracy": null,
  "completenessScore": 0.88,
  "judgeOverallScore": 0.86,
  "regressionDetected": false
}
```

---

## 4. Reliability, Retry, DLT & Idempotency Guarantees

1. **Idempotent Consumers:** Every consumer records `(event_id, consumer_group)` in its service-owned `processed_events` table within the same `@Transactional` boundary as its state mutation. Duplicate deliveries are skipped and logged at `DEBUG`.
2. **Retry Policy:** Spring Kafka `DefaultErrorHandler` with `ExponentialBackOff(initialInterval=1000ms, multiplier=2.0, maxElapsedTime=10000ms)` (3 retries for transient DB/network/provider errors). Non-retryable exceptions (`DeserializationException`, `IllegalArgumentException`) skip retries and go straight to DLT.
3. **Dead-Letter Topics (DLT):** `DeadLetterPublishingRecoverer` publishes exhausted records to `<original-topic>.dlt` with original headers, exception class, stack trace summary, and failure timestamp.
4. **Correlation Propagation:** Producers attach `X-Correlation-Id` as a Kafka record header; consumers restore it into SLF4J MDC for structured JSON logging.
