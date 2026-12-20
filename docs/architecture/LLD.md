# Low-Level Design (LLD) — Sentinel AI

**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)

---

## 1. Monorepo & Shared Module Layout

```text
sentinel-ai/
├── pom.xml                             # Parent Maven POM (Java 21, Boot 3.5.16, Cloud 2025.0.5, AI 1.1.5)
├── mvnw / mvnw.cmd / .mvn/             # Maven Wrapper for reproducible builds
├── contracts/
│   ├── sentinel-event-contracts/       # Lightweight Java module: EventEnvelope + JSON DTOs + Topic constants
│   └── schemas/                        # JSON Schema files for documentation & contract validation
├── services/
│   ├── api-gateway/                    # Spring Cloud Gateway (WebFlux) + Redis Rate Limiter
│   ├── auth-service/                   # Users, Roles, JWT, Refresh Tokens, Audit Log
│   ├── telemetry-service/              # Ingestion, Idempotency, Query, Retention
│   ├── observability-service/          # Topology, Deterministic Anomaly Engine, Correlator
│   ├── ai-diagnosis-service/           # Spring AI + Gemini, Prompt Registry, @Tool callbacks
│   └── evaluation-service/             # Golden Datasets, Det. Evaluators, LLM Judge, Runner
├── simulator/
│   └── telemetry-simulator/            # Standalone Java CLI simulator (5 services, seeded scenarios)
├── frontend/
│   └── sentinel-dashboard/             # Next.js 15 + React 19 + TypeScript + Tailwind + shadcn/ui
├── infrastructure/
│   ├── postgres/init/                  # Creates 5 isolated databases on first boot
│   ├── prometheus/                     # Scrape configs
│   ├── grafana/provisioning/           # Datasources & pre-built Sentinel AI dashboards
│   └── otel/                           # OTel collector config
└── docs/                               # PRD, HLD, LLD, ADRs, DB, Events, API, Testing, Deployment
```

**Design Rule:** `sentinel-event-contracts` contains *only* pure Java records, enums, and topic/header constants (zero Spring Boot, zero JPA, zero business logic) so services share strongly-typed Kafka contracts without coupling their domain models.

---

## 2. Service-by-Service Low-Level Design

### 2.1 Standard Backend Package Structure
Every Spring Boot microservice follows a clean, consistent package layout:
```text
com.sentinel.<service>/
├── config/          # Security, Kafka, Redis, OpenAPI, RestClient, AI configuration
├── controller/      # REST controllers (thin: validation + delegation only)
├── dto/             # Request/Response Java records with Jakarta Bean Validation
├── domain/          # JPA entities & domain enums
├── repository/      # Spring Data JPA repositories
├── service/         # Business logic & transactional boundaries
├── messaging/       # Kafka producers, consumers, idempotency guard, DLT handlers
└── exception/       # Domain exceptions + @RestControllerAdvice GlobalExceptionHandler
```

---

### 2.2 API Gateway (`api-gateway`, Port `8080`)
- **Stack:** `spring-cloud-starter-gateway-server-webflux`, `spring-boot-starter-data-redis-reactive`, `jjwt`.
- **Filters:**
  1. `CorrelationIdGlobalFilter`: Reads `X-Correlation-Id` or generates UUIDv4; injects into request & response headers and MDC.
  2. `JwtAuthenticationGatewayFilter`: Validates Bearer JWT on protected routes; rejects invalid/expired tokens with `401 Unauthorized` (RFC 7807 `ProblemDetail`).
  3. `RequestRateLimiter`: Redis token-bucket limiter (e.g., `50 req/s` burst `100` for `/api/v1/telemetry/**`; `20 req/s` for standard UI APIs; `5 req/s` for `/api/v1/auth/login`).
- **CORS:** Configured via environment variable `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`).

---

### 2.3 Auth Service (`auth-service`, Port `8086`)
- **Endpoints:**
  - `POST /api/v1/auth/register` (Admin or initial bootstrap)
  - `POST /api/v1/auth/login` -> `{ accessToken, refreshToken, expiresIn, user }`
  - `POST /api/v1/auth/refresh` -> Rotates refresh token, revokes old token
  - `POST /api/v1/auth/logout` -> Revokes refresh token
  - `GET /api/v1/auth/me` -> Current authenticated user profile & roles
  - `GET /api/v1/audit-logs` (`ADMIN` only)
- **Seed Data (Dev Profile):** Default `admin@sentinel.local` (`ADMIN`), `engineer@sentinel.local` (`ENGINEER`), `viewer@sentinel.local` (`VIEWER`) seeded via Flyway/dev initializer with passwords configurable via env.

---

### 2.4 Telemetry Service (`telemetry-service`, Port `8081`)
- **Endpoints:**
  - `POST /api/v1/telemetry/logs` (single & `/batch`)
  - `POST /api/v1/telemetry/metrics` (single & `/batch`)
  - `POST /api/v1/telemetry/traces` (single & `/batch`)
  - `GET /api/v1/telemetry/logs?serviceName=&environment=&level=&from=&to=&traceId=&page=&size=`
  - `GET /api/v1/telemetry/metrics?serviceName=&environment=&metricName=&from=&to=`
  - `GET /api/v1/telemetry/traces?serviceName=&traceId=&from=&to=`
  - `GET /api/v1/telemetry/deployments?serviceName=&from=&to=` (deployment markers for AI tool calling)
- **Idempotency:** Each telemetry item carries a client-provided `eventId` (UUID). `telemetry_events` has a `UNIQUE(event_id)` constraint; duplicate submissions return `200 OK` with `duplicate: true` and are NOT re-published to Kafka.
- **Retention & Aggregation:** Scheduled `@Scheduled` job runs hourly:
  - Rolls up raw `metric_records` older than `RETENTION_RAW_HOURS` (default 24h) into `metric_rollups_hourly` (min, max, avg, p95, count).
  - Purges raw `log_records`, `metric_records`, `trace_records` older than `RETENTION_DAYS` (default 7 days).

---

### 2.5 Observability Service (`observability-service`, Port `8082`)
- **Service Topology APIs:**
  - `POST /api/v1/services`, `GET /api/v1/services`, `GET /api/v1/services/{name}`
  - `POST /api/v1/services/dependencies`, `GET /api/v1/topology` (returns nodes + edges + active anomaly counts for React Flow)
- **Deterministic Anomaly Detection Engine (Pure Java, Zero LLM):**
  - Configurable rules stored in `anomaly_rules` table (`serviceName`, `metricName`, `ruleType`, `warningThreshold`, `criticalThreshold`, `windowMinutes`, `minSamples`, `enabled`).
  - Implemented Detectors (`AnomalyDetector` strategy interface):
    1. `StaticThresholdDetector`: Triggers when metric exceeds configured upper/lower bound (e.g., `db.pool.active_ratio > 0.90`, `jvm.memory.used_ratio > 0.85`).
    2. `RollingAverageDetector`: Computes moving-window mean $\mu$ and std-dev $\sigma$ over recent `N` samples; triggers when $|x - \mu| > k \cdot \sigma$ (default $k = 3.0$, min 10 samples).
    3. `ErrorRateDetector`: Computes ratio of `ERROR` logs or `HTTP 5xx` traces in sliding 5-minute window; triggers when error rate > threshold (default 5% warning, 15% critical).
    4. `LatencySpikeDetector`: Evaluates p95 trace/request duration against baseline p95; triggers when current p95 > `2.5x` baseline and > min absolute ms.
    5. `TrafficDeviationDetector`: Detects sudden request volume drop (>50% drop) or surge (>200% spike) against rolling baseline.
    6. `ConsumerLagDetector`: Monitors `kafka.consumer.lag` metric for sustained growth or threshold breach.
- **Cross-Service Correlator:**
  - Runs on every newly detected anomaly within a configurable correlation window (default 3 minutes).
  - Computes a **Correlation Evidence Score** from explicit signals (never time-proximity alone):
    - Shared `traceId` or `correlationId` (+0.50)
    - Direct or 2-hop directed path in `service_dependencies` (+0.35)
    - Temporal ordering consistent with dependency direction (downstream fails first or concurrently with upstream timeout) (+0.15)
  - Groups anomalies into a `CorrelationGroup` only when score >= `0.50`. Records `candidateRootService`, `upstreamAffectedServices`, `downstreamAffectedServices`, and `correlationRationale`.
- **Anomaly Lifecycle:** `DETECTED` -> `INVESTIGATING` -> `DIAGNOSED` -> `RESOLVED`, with audit timestamps and Kafka events.

---

### 2.6 AI Diagnosis Service (`ai-diagnosis-service`, Port `8083`)
- **Spring AI + Google Gemini Integration:**
  - Dependency: `org.springframework.ai:spring-ai-starter-model-google-genai` (BOM `1.1.5`).
  - Uses `ChatClient.Builder` configured with default model (`gemini-2.5-flash`), configurable temperature (`0.2` default for diagnostic determinism), and structured output mapping via `.entity(DiagnosisOutputDto.class)`.
  - For offline evaluation overrides, constructs per-request `GoogleGenAiChatOptions` (model, temperature, maxOutputTokens).
- **Controlled Spring AI Tools (`DiagnosisTools` component with `@Tool`):**
  1. `getServiceMetrics(String serviceName, int windowMinutes)` -> bounded (max 120 min, max 50 points) REST call to `telemetry-service`.
  2. `getRecentLogs(String serviceName, int windowMinutes, String minLevel)` -> bounded (max 50 log lines, truncated messages) REST call to `telemetry-service`.
  3. `getServiceDependencies(String serviceName)` -> REST call to `observability-service`.
  4. `getRecentDeployments(String serviceName, int windowHours)` -> REST call to `telemetry-service`.
  5. `getRelatedAnomalies(String serviceName, int windowMinutes)` -> REST call to `observability-service`.
  6. `getHistoricalDiagnoses(String serviceName, int limit)` -> local DB query (max 5 resolved diagnoses).
  - Every tool validates inputs (alphanumeric service name allowlist, bounded windows) and logs every tool invocation in `model_executions.tool_calls_json`.
- **Structured Output Contract (`DiagnosisOutputDto`):**
  ```java
  public record DiagnosisOutputDto(
      @NotBlank String summary,
      @NotEmpty List<RootCauseHypothesisDto> rootCauseHypotheses,
      @NotNull List<String> affectedServices,
      @NotEmpty List<String> recommendedInvestigations,
      @NotNull List<String> missingEvidence,
      @NotNull List<String> limitations,
      @NotNull Severity severity
  ) {}
  ```
  *(Note: `confidence` on each hypothesis is explicitly documented and displayed as an uncalibrated model self-estimate, not a calibrated statistical probability.)*
- **Prompt Management:**
  - `prompt_versions` table stores `(id, promptKey, version, roleType [SYSTEM|DIAGNOSIS|JUDGE], templateText, modelDefaultsJson, active, createdBy, createdAt)`.
  - Prompts are seeded via Flyway (`v1.0.0`), editable/versionable via API (`ADMIN`), never hardcoded in service logic.
- **Failure Handling:**
  - Malformed JSON / schema validation failure -> 1 repair retry with schema error feedback -> if still invalid, persist diagnosis with status `FAILED_VALIDATION`, raw output captured for evaluation/debugging, and publish failure event.
  - Gemini API timeout/5xx -> Resilience4j/Spring Retry (2 retries with exponential backoff) -> persist `FAILED_PROVIDER` status and send Kafka event to retry/DLT.

---

### 2.7 Evaluation Service (`evaluation-service`, Port `8084`)
- **Dual-Track Evaluation Architecture (Deterministic vs. LLM-as-a-Judge):**
  - **Track A — Deterministic Java Evaluators (`DeterministicEvaluator`):**
    1. `SchemaValidityEvaluator`: Checks JSON parseability, required fields, non-empty summary/hypotheses/recommendations, valid severity enum, confidence in `[0.0, 1.0]`.
    2. `EvidenceGroundingEvaluator`: Cross-references numeric metrics, log snippets, and service names cited in `evidence[]` against the actual supplied telemetry context. Computes `groundingScore` (`supportedClaims / totalCitableClaims`).
    3. `HallucinationDetectorEvaluator`: Flags fabricated metric values, nonexistent service names, or nonexistent error codes/trace IDs not present in supplied telemetry or topology. Produces `hallucinationCount` and `hallucinationFreeScore`.
    4. `RootCauseAccuracyEvaluator` *(Offline / Confirmed Ground Truth only)*: Normalized keyword/concept/canonical-cause matching against `expectedRootCause` + `rootCauseAliases` (returns `null` when ground truth is absent — never fabricated!).
    5. `AffectedServicesEvaluator` *(Offline / Confirmed Ground Truth only)*: Precision, Recall, and F1 against `expectedAffectedServices`.
    6. `CompletenessEvaluator`: Checks coverage of expected evidence items and presence of `missingEvidence`/`limitations` when telemetry is partial.
    7. `OperationalLimitsEvaluator`: Verifies `latencyMs <= maxLatencyMs` and `totalTokens <= maxTokens`; computes estimated USD cost from configurable `model_pricing` table (`inputPricePer1MTokens`, `outputPricePer1MTokens`).
  - **Track B — LLM-as-a-Judge (`LlmJudgeEvaluator`):**
    - Uses Spring AI `ChatClient` + Gemini with a dedicated, versioned `JUDGE` prompt (`judge-v1.0.0`).
    - Evaluates 5 qualitative dimensions (`1.0–5.0` normalized to `0.0–1.0`): `diagnosisRelevance`, `evidenceGroundedReasoning`, `recommendationQuality`, `explanationClarity`, `unsupportedAssertionsPenalty`.
    - Returns structured `JudgeOutputDto(scores, explanation, supportingObservations, identifiedIssues, evaluationConfidence)`.
    - Persists `judgeModel`, `judgePromptVersion`, and judge token/latency cost.
- **Golden Evaluation Dataset (`SC-001` through `SC-012`):**
  - Seeded in PostgreSQL via Flyway + JSON fixture files (`docs/evaluation/golden-dataset-v1.json`):
    - `SC-001`: Database connection pool exhaustion (`payment-service` -> `postgres-payments`)
    - `SC-002`: Redis connection timeout (`order-service` -> `redis-cache`)
    - `SC-003`: Payment API latency spike (`payment-service` external gateway degradation)
    - `SC-004`: JVM memory exhaustion / OOM (`inventory-service`)
    - `SC-005`: Downstream service unavailability (`notification-service` down, `order-service` retries)
    - `SC-006`: Kafka consumer lag spike (`notification-service` consumer group)
    - `SC-007`: Database query performance degradation (slow unindexed query in `order-service`)
    - `SC-008`: Elevated HTTP 5xx rate (`api-gateway` -> `order-service` bad deployment)
    - `SC-009`: Network timeout between services (`order-service` -> `inventory-service`)
    - `SC-010`: Cascading failure across dependent services (`postgres` -> `payment` -> `order` -> `api-gateway`)
    - `SC-011`: Insufficient / ambiguous telemetry (tests that AI reports `missingEvidence` instead of hallucinating certainty!)
    - `SC-012`: Noisy concurrent unrelated warning (tests that AI does not conflate temporally-close unrelated services)
- **Offline Evaluation Runner:**
  - `POST /api/v1/evaluations/runs` returns `202 Accepted` with `runId` and executes asynchronously on a bounded `ThreadPoolTaskExecutor`.
  - For each `EvaluationCase` in the dataset: invokes `ai-diagnosis-service` internal evaluation endpoint (`POST /internal/v1/diagnose-scenario`) with the case's synthetic telemetry + topology + requested `(modelName, promptVersion, temperature, toolsEnabled)`, then runs all Track A + Track B evaluators, persists `EvaluationResult`, and updates aggregate `EvaluationRun` metrics.
  - Supports **Consistency** evaluation (`repetitions > 1`, computes score variance across repeated runs of the same scenario).
  - **Regression Detection:** Compares a run against a baseline run or configured thresholds (`minAccuracy`, `minGrounding`, `maxHallucinationRate`, `minSchemaValidity`, `maxP95LatencyMs`) and flags `REGRESSION_DETECTED` with per-metric deltas.
- **Online Evaluation Pipeline:**
  - Consumes `diagnosis.completed` from Kafka, runs Track A (applicable online metrics: schema validity, grounding, hallucination, completeness, operational limits) + Track B (if enabled), persists `EvaluationResult(mode=ONLINE)`, publishes `evaluation.completed`.
  - Exposes `POST /api/v1/evaluations/feedback` for engineers to record confirmed root causes and ratings, retroactively enabling accuracy tracking.

---

### 2.8 Frontend Architecture (`frontend/sentinel-dashboard`, Port `3000`)
- **Stack:** Next.js 15 (App Router), React 19, TypeScript (strict), Tailwind CSS, shadcn/ui (Radix primitives), Recharts, `@xyflow/react` (React Flow), TanStack Query (or clean typed fetch hooks with SWR/React Query).
- **Theme:** Dark-first (`#09090B` obsidian canvas, `#111114` elevated surfaces, `#27272A` hairline borders, `#3B82F6` primary accent, `#10B981` healthy, `#F59E0B` degraded, `#EF4444` critical, monospace font for IDs/logs/metrics).
- **Auth Handling:** JWT stored in memory / HttpOnly cookie proxy via Next.js route handlers (never exposing secrets); automatic refresh on `401`.
- **Route Map:**
  - `/login`
  - `/` (Overview Dashboard)
  - `/topology` (Interactive React Flow Service Topology)
  - `/services/[serviceName]` (Service Details)
  - `/telemetry` (Telemetry Explorer: Logs, Metrics, Traces)
  - `/anomalies` & `/anomalies/[id]`
  - `/diagnoses/[id]` (AI Diagnosis Details)
  - `/evaluations` (Evaluation Dashboard)
  - `/evaluations/datasets` (Dataset Management)
  - `/evaluations/runs/[id]` (Experiment Details + Case Drill-down)
  - `/evaluations/compare` (Model & Prompt Comparison)
  - `/settings` (Thresholds, Pricing Metadata, Prompt Versions, Users)
