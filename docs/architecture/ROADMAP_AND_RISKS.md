# Implementation Roadmap, Environment Audit & Risk Register — Sentinel AI

**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)

---

## 1. Local Environment Audit (2026-12-20)

| Component | Detected Version / Value | Status |
| :--- | :--- | :--- |
| **Workspace** | `D:\Development\SpringBoot stuff\SentinelAI` (empty Git repo, no commits) | Ready |
| **OS** | Windows 11 (`amd64`), 12 logical CPUs | Ready |
| **Java** | Oracle JDK `21.0.9` | Ready |
| **Maven** | Apache Maven `3.9.9` (will also generate Maven Wrapper `./mvnw`) | Ready |
| **Node.js / npm** | Node `v24.18.0`, npm `11.16.0` | Ready |
| **Git** | `2.35.0.windows.1` | Ready |
| **Docker / Compose** | Docker `29.6.2`, Docker Compose `v5.3.1` (daemon running) | Ready |
| **Host RAM / Docker VM RAM** | `~7.35 GB` Host RAM / `~3.57 GB` Docker VM RAM | **Constraint — see Risk R-01** |
| **Disk Space** | `D:` **66.5 GB free** / `C:` **4.2 GB free** | **Constraint — see Risk R-02** |
| **Missing Local Dependencies** | None for core build. Optional: `GEMINI_API_KEY` env var needed in Phase 4+ for live Gemini calls (mocked in CI/tests). | Action before Phase 4 |

---

## 2. Finalized Technology & Version Matrix

| Layer | Technology | Pinned Version |
| :--- | :--- | :--- |
| Language / Runtime | Java | `21` |
| Backend Framework | Spring Boot | `3.5.16` |
| API Gateway | Spring Cloud (`spring-cloud-dependencies`) | `2025.0.3` (*Northfields*) |
| AI Framework | Spring AI (`spring-ai-bom`) | `1.1.5` (`spring-ai-starter-model-google-genai`) |
| LLM Provider | Google Gemini | `gemini-2.5-flash` (default), `gemini-2.5-pro` (comparison) |
| Messaging | Apache Kafka (KRaft mode) | `3.9.0` |
| Primary Database | PostgreSQL + Flyway | `16-alpine` |
| Cache / Rate Limit | Redis | `7-alpine` |
| Testing | JUnit 5, Mockito, Spring Boot Test, Testcontainers | Managed by Boot 3.5.16 BOM |
| Observability | Micrometer, Prometheus, Grafana, OpenTelemetry, Logstash Logback | Managed by Boot 3.5.16 BOM |
| Frontend | Next.js 15, React 19, TypeScript 5, Tailwind CSS, shadcn/ui, Recharts, `@xyflow/react` | Locked in `package-lock.json` |

---

## 3. Detailed Phase-by-Phase Implementation Roadmap

### Phase 1 — Project Foundation
- Create monorepo directory structure (`contracts/`, `services/`, `simulator/`, `frontend/`, `infrastructure/`, `docs/`).
- Initialize multi-module parent `pom.xml`, Maven Wrapper (`mvnw`), and `sentinel-event-contracts` module.
- Scaffold all 6 Spring Boot services (`api-gateway`, `auth-service`, `telemetry-service`, `observability-service`, `ai-diagnosis-service`, `evaluation-service`) with `/actuator/health`, structured logging, and compile verification.
- Scaffold Next.js 15 frontend (`frontend/sentinel-dashboard`) with Tailwind + shadcn/ui dark theme foundation.
- Create `.gitignore`, `.env.example`, PostgreSQL 5-DB init script, and profiled `docker-compose.yml` (`infra`, `monitoring`, `full-stack`, `testing`).
- Start `infra` profile and verify PostgreSQL (all 5 DBs), Kafka (KRaft topic creation), and Redis (`PING`).

### Phase 2 — Core Backend & Security
- Implement `auth-service` (Flyway migrations, User/Role/RefreshToken/AuditLog, JWT issuance, BCrypt, RBAC, dev seed users, unit & MockMvc tests).
- Implement `api-gateway` (routes, JWT validation filter, Correlation ID filter, CORS, Redis rate limiter).
- Implement `telemetry-service` (Flyway migrations, log/metric/trace/deployment ingestion + batch APIs, `eventId` idempotency, Kafka `telemetry.ingested` producer, query APIs, hourly rollup & retention scheduler, unit + Testcontainers tests).
- Implement `observability-service` base (Flyway migrations, Kafka consumer + idempotency + DLT setup, service registry & dependency CRUD).

### Phase 3 — Observability Engine & Simulator
- Implement all 6 deterministic Java anomaly detectors (`StaticThreshold`, `RollingAverage`, `ErrorRate`, `LatencySpike`, `TrafficDeviation`, `ConsumerLag`) + configurable `anomaly_rules` API.
- Implement Cross-Service Correlator (trace/correlation ID + topology graph + window evidence scoring) and Anomaly Lifecycle (`DETECTED -> INVESTIGATING -> DIAGNOSED -> RESOLVED`).
- Build `simulator/telemetry-simulator` simulating 5 services (`api-gateway`, `order-service`, `payment-service`, `inventory-service`, `notification-service`) with deterministic seeds and all failure scenarios.
- Verify **Workflow A** and **Workflow B** end-to-end with simulator data.

### Phase 4 — AI Diagnosis Engine
- Integrate `spring-ai-starter-model-google-genai` in `ai-diagnosis-service` with Flyway schema (`prompt_versions`, `model_executions`, `diagnoses`, hypotheses/evidence/recommendations).
- Implement versioned Prompt Registry (`SYSTEM` and `DIAGNOSIS` v1.0.0) and CRUD APIs.
- Implement all 6 bounded, validated `@Tool` functions calling `telemetry-service`, `observability-service`, and historical diagnoses.
- Implement structured output mapping (`DiagnosisOutputDto`), malformed-output repair retry, provider failure handling, token/latency tracking, and `diagnosis.completed` publisher.
- Implement `/internal/v1/diagnose-scenario` for isolated offline golden-dataset runs.
- Write mocked `ChatModel` unit/integration tests + live Gemini verification test (when `GEMINI_API_KEY` is supplied) to verify **Workflow C**.

### Phase 5 — Evaluation Engine
- Implement `evaluation-service` Flyway schema and seed Golden Evaluation Dataset (`SC-001` through `SC-012`) with explicit ground truth.
- Implement all Track A deterministic Java evaluators (schema, grounding, hallucination detection, root cause matching, affected-service F1, completeness, latency/token/cost limits).
- Implement Track B LLM-as-a-Judge with versioned judge prompt (`judge-v1.0.0`).
- Implement Online Evaluation Pipeline (`diagnosis.completed` consumer -> evaluate -> persist -> `evaluation.completed`) and Engineer Feedback API.
- Implement Async Offline Evaluation Runner, side-by-side experiment comparison, consistency repetitions, and regression detection.
- Verify **Workflow D** and **Workflow E** end-to-end.

### Phase 6 — Frontend Dashboard
- Implement authentication flow (`/login`, JWT refresh, role-aware navigation).
- Implement Overview Dashboard, Interactive Service Topology (`@xyflow/react`), Service Details, and Telemetry Explorer (Recharts + log/trace inspector).
- Implement Anomaly Explorer/Details and AI Diagnosis Details (with uncalibrated confidence disclaimer, evidence cards, tool-call trace, token/latency/prompt badges).
- Implement Evaluation Dashboard, Dataset Management (CRUD + trigger runs), Experiment Details (failed-case drill-down), Model/Prompt Comparison, and Settings.

### Phase 7 — Integration, Chaos & Reliability Testing
- End-to-end verification of Workflows A–E.
- Fault-injection tests: duplicate Kafka events, Kafka consumer retries & DLT routing, Gemini API unavailability/timeouts, malformed LLM JSON output, evaluation failure isolation.
- Full Testcontainers integration suite + frontend build/component checks.

### Phase 8 — Deployment, Monitoring & Release
- Multi-stage slim Dockerfiles for all backend services and frontend.
- Prometheus scrape configs + Grafana dashboards for Sentinel AI self-monitoring + OTel collector setup.
- GitHub Actions CI workflows (backend build/test, frontend lint/build, Docker image builds).
- Complete documentation (`README.md`, API docs, local dev guide, deployment guide, troubleshooting guide, demo scripts) and clean-start verification.

---

## 4. Technical & Operational Risk Register

| ID | Risk | Severity | Mitigation |
| :--- | :--- | :---: | :--- |
| **R-01** | **Docker VM RAM is 3.57 GB** — running Kafka + Postgres + Redis + 6 JVMs + Next.js simultaneously can OOM. | High | Use Kafka KRaft (no ZooKeeper), single Postgres with 5 DBs, Alpine images, explicit `mem_limit`, bounded JVM heaps (`-Xmx224m`), and Compose profiles (`infra`, `monitoring`, `full-stack`). |
| **R-02** | **Drive `C:` has only 4.2 GB free** — Docker image layers and Maven/npm caches default to `C:`. | High | Use slim multi-stage images (`eclipse-temurin:21-jre-alpine`, `node:24-alpine`), reuse base layers across services, and recommend moving Docker Desktop data root / cleaning unused images if `C:` drops below 2 GB. |
| **R-03** | **LLM Hallucination or Malformed Structured Output** from Gemini. | Medium | Strict system prompts forbidding invented telemetry, Bean Validation on `DiagnosisOutputDto`, 1-shot schema-repair retry, deterministic hallucination evaluator, and `FAILED_VALIDATION` fallback state. |
| **R-04** | **CI / Automated Tests Depending on Live Gemini API** (cost, rate limits, flakiness). | Medium | Mock `ChatModel` in all unit/integration tests by default; gate live Gemini smoke tests behind an explicit Maven profile / `@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY")`. |
| **R-05** | **Confusing Customer Telemetry with Sentinel AI's Own Telemetry.** | Medium | Customer telemetry flows exclusively via `/api/v1/telemetry/**` -> `sentinel_telemetry`; Sentinel AI self-monitoring uses `/actuator/prometheus` + OTLP -> Prometheus/Grafana. |
| **R-06** | **False Causality in Cross-Service Anomaly Correlation.** | Medium | Correlator requires explicit structural/trace evidence (`traceId`/`correlationId` or topology path) with minimum score threshold `>= 0.50`; temporal proximity alone never creates a causal link. |
