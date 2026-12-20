# Product Requirements Document (PRD) — Sentinel AI

**Product Name:** Sentinel AI  
**Category:** Intelligent Observability, Distributed Systems Diagnosis & AI Evaluation Platform  
**Tagline:** *"Understand failures. Discover root causes. Trust your AI."*  
**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)

---

## 1. Executive Summary

Modern microservice architectures generate high volumes of logs, metrics, and distributed traces. When incidents occur, engineers spend critical mean-time-to-resolution (MTTR) correlating signals across services and sifting through noisy telemetry. While Large Language Models (LLMs) can assist with root cause analysis (RCA), unverified AI outputs introduce hallucination risk, non-determinism, and silent quality regressions across prompt or model changes.

**Sentinel AI** solves both problems in a single integrated platform:
1. **Deterministic Observability & Correlation:** Ingests logs, metrics, and traces; models service topology; detects anomalies deterministically in Java; and correlates cross-service impact without relying on LLMs for numeric math.
2. **Evidence-Backed AI Diagnosis:** Uses Spring AI and Google Gemini with controlled tool calling, versioned prompts, and structured output schemas to produce grounded root-cause hypotheses, explicitly separating confirmed facts from hypotheses and missing evidence.
3. **First-Class AI Evaluation:** Independently evaluates every AI diagnosis (online) and golden-dataset benchmark suite (offline) using both deterministic code evaluators and versioned LLM-as-a-Judge evaluators, enabling regression detection and model/prompt comparison.

---

## 2. Target Users & Roles

| Role | RBAC Role | Primary Goals |
| :--- | :--- | :--- |
| **SRE / On-Call Engineer** | `ENGINEER` | Monitor service health, inspect correlated anomalies, review evidence-backed AI diagnoses, provide ground-truth feedback after incident resolution. |
| **AI / Platform Engineer** | `ADMIN` | Manage diagnosis & judge prompt versions, curate golden evaluation datasets, run offline benchmarks, compare models/prompts, detect quality regressions, configure anomaly thresholds. |
| **Engineering Manager / Stakeholder** | `VIEWER` | View system health overview, service topology, diagnosis summaries, and AI reliability/cost/latency trends (read-only). |

---

## 3. Core Questions Sentinel AI Must Answer

1. What is happening in my distributed application right now?
2. Which services are experiencing abnormal behaviour?
3. What caused the observed failure?
4. Which other services are affected (upstream/downstream)?
5. What concrete telemetry evidence supports the diagnosis?
6. What should the engineering team investigate next?
7. How reliable, grounded, and hallucination-free is the AI-generated diagnosis?
8. Is the latest AI model or prompt version measurably better than the previous version?

---

## 4. Functional Requirements

### 4.1 Telemetry Ingestion & Querying (`telemetry-service`)
- **FR-TEL-01:** Ingest structured `LOG`, `METRIC`, and `TRACE` events via REST APIs (single and batch endpoints) with schema validation.
- **FR-TEL-02:** Enforce idempotency via unique `eventId` (prevent duplicate ingestion and duplicate Kafka publishing).
- **FR-TEL-03:** Publish validated telemetry events to Kafka (`telemetry.ingested`).
- **FR-TEL-04:** Provide filtered query APIs by `serviceName`, `environment`, time range, `logLevel`, `metricName`, `traceId`, and `correlationId`.
- **FR-TEL-05:** Enforce configurable retention and rollup/aggregation policies so raw telemetry does not grow unbounded.

### 4.2 Deterministic Observability & Topology (`observability-service`)
- **FR-OBS-01:** Maintain a service registry (`ServiceNode`) and directed dependency graph (`ServiceDependency`) with health state (`HEALTHY`, `DEGRADED`, `DOWN`).
- **FR-OBS-02:** Consume telemetry from Kafka and execute deterministic Java anomaly detection algorithms:
  - Static threshold checks
  - Rolling average & moving-window z-score / deviation
  - Error-rate monitoring (HTTP 5xx / ERROR log ratio)
  - Latency spike detection (p95 / mean latency)
  - Traffic deviation detection
  - Kafka consumer lag detection
- **FR-OBS-03:** Correlate anomalies across services using timestamps, `traceId`, `correlationId`, topology edges, and time windows — identifying candidate upstream/downstream impact without asserting false causality solely from temporal proximity.
- **FR-OBS-04:** Track anomaly lifecycle: `DETECTED -> INVESTIGATING -> DIAGNOSED -> RESOLVED`.
- **FR-OBS-05:** Publish `anomaly.detected` and `anomaly.correlated` events to Kafka.

### 4.3 AI Diagnosis Engine (`ai-diagnosis-service`)
- **FR-AI-01:** Consume `anomaly.correlated` (and manual `diagnosis.requested`) events from Kafka.
- **FR-AI-02:** Use Spring AI `ChatClient` with Google Gemini (`spring-ai-starter-model-google-genai`) and structured output mapping into validated Java DTOs.
- **FR-AI-03:** Expose controlled, read-only Spring AI `@Tool` functions (`getServiceMetrics`, `getRecentLogs`, `getServiceDependencies`, `getRecentDeployments`, `getRelatedAnomalies`, `getHistoricalDiagnoses`) with strict input validation.
- **FR-AI-04:** Enforce grounding rules: never invent metrics/logs, distinguish confirmed facts from hypotheses, list `missingEvidence` and `limitations`, and avoid false certainty.
- **FR-AI-05:** Manage versioned system/diagnosis prompts in PostgreSQL and record `modelName`, `promptVersion`, `temperature`, `inputTokens`, `outputTokens`, and `latencyMs` for every execution.
- **FR-AI-06:** Handle malformed LLM responses and provider outages gracefully with bounded retries and structured failure recording.
- **FR-AI-07:** Publish `diagnosis.completed` to Kafka.

### 4.4 AI Evaluation Platform (`evaluation-service`)
- **FR-EVAL-01:** Maintain a versioned Golden Evaluation Dataset (starting with 12 hand-crafted scenarios `SC-001` through `SC-012`) with explicit ground truth (root cause, expected evidence, affected services, acceptable recommendations).
- **FR-EVAL-02:** Implement deterministic Java evaluators: schema validity, required fields, ground-truth root cause matching, evidence reference validation against supplied telemetry, hallucinated/nonexistent reference detection, affected-service recall/precision, completeness, latency limits, and token/cost limits.
- **FR-EVAL-03:** Implement LLM-as-a-Judge using Spring AI + Gemini with versioned judge prompts returning structured scores, explanations, supporting observations, identified issues, and evaluation confidence. Keep deterministic and LLM-judge scores strictly separated.
- **FR-EVAL-04:** Support **Online Evaluation** (automatically triggered by `diagnosis.completed`; computes applicable non-ground-truth metrics without fabricating accuracy; supports later human feedback & confirmed root causes).
- **FR-EVAL-05:** Support **Offline Evaluation** (asynchronous execution of a dataset against a selected model, prompt version, temperature, and tool configuration; persists run & per-case results; detects regressions against configurable thresholds; compares two or more runs side-by-side).

### 4.5 Telemetry Simulator (`simulator/telemetry-simulator`)
- **FR-SIM-01:** Simulate at least 5 realistic microservices (`api-gateway`, `order-service`, `payment-service`, `inventory-service`, `notification-service`) communicating via actual `telemetry-service` HTTP APIs.
- **FR-SIM-02:** Support configurable normal traffic and failure scenarios (DB connection pool exhaustion, Redis timeouts, payment latency spike, elevated 5xx, Kafka consumer lag, downstream unavailability, cascading failure) with deterministic random seeds.

### 4.6 Web Dashboard (`frontend/sentinel-dashboard`)
- **FR-UI-01:** Dark-first, developer-infrastructure Next.js + TypeScript + Tailwind + shadcn/ui application covering all 13 required views:
  1. Login & Authentication
  2. Overview Dashboard
  3. Service Topology (interactive React Flow graph)
  4. Service Details
  5. Telemetry Explorer (logs, metrics charts via Recharts, traces)
  6. Anomaly Explorer
  7. Anomaly Details
  8. AI Diagnosis Details (explicitly labeling model confidence as uncalibrated)
  9. Evaluation Dashboard
  10. Dataset Management (CRUD + trigger runs)
  11. Evaluation Experiment Details (case-level drill-down)
  12. Model & Prompt Comparison
  13. Settings & Configuration

---

## 5. Non-Functional Requirements

- **Security:** JWT authentication, BCrypt password hashing, RBAC (`ADMIN`, `ENGINEER`, `VIEWER`), CORS policy, Redis-backed rate limiting at API Gateway, audit logging on sensitive mutations, zero hardcoded secrets, zero API keys exposed to frontend.
- **Reliability:** Idempotent Kafka consumers, exponential backoff retries, Dead-Letter Topics (DLT), graceful degradation when Gemini API is unavailable.
- **Observability of Sentinel AI:** Spring Boot Actuator health/readiness probes, Micrometer + Prometheus metrics, Grafana dashboards, OpenTelemetry tracing, structured JSON logs — strictly separated from simulated customer telemetry.
- **Testability:** JUnit 5, Mockito, Spring Boot Test, Testcontainers (PostgreSQL, Kafka, Redis), mockable Gemini `ChatModel` so CI never requires live paid Gemini calls.
- **Resource Efficiency:** Must run reliably within local development constraints (~3.5 GB Docker VM RAM) via Kafka KRaft mode, JVM heap bounds, and Docker Compose profiles.

---

## 6. End-to-End Workflows (Definition of Done)

- **Workflow A (Telemetry):** Simulator -> Telemetry Service -> Kafka (`telemetry.ingested`) -> Observability Service -> PostgreSQL persistence.
- **Workflow B (Anomaly Detection):** Simulator abnormal scenario -> Observability Service deterministic detection -> Cross-service correlation -> Dashboard updates.
- **Workflow C (AI Diagnosis):** `anomaly.correlated` -> AI Diagnosis Service -> Context & Tool calls -> Gemini via Spring AI -> Structured diagnosis persisted -> Dashboard display.
- **Workflow D (Online Evaluation):** `diagnosis.completed` -> Evaluation Service -> Deterministic + optional LLM-Judge evaluators -> Results persisted -> Dashboard updates.
- **Workflow E (Offline Evaluation):** User selects Golden Dataset + Model + Prompt -> Async evaluation runner -> Case-level & aggregate metrics persisted -> Side-by-side comparison & regression detection.
