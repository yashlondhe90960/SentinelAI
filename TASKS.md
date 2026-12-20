# Sentinel AI — Master Task Checklist

## Phase 0 — Discovery & Architecture
- [x] Inspect workspace and Git status
- [x] Verify Java, Maven, Node.js, Git, Docker, and Docker Compose versions
- [x] Inspect Docker availability and host/VM resources
- [x] Verify Spring Boot, Spring Cloud, and Spring AI Google Gemini compatibility
- [x] Finalize pinned technology versions
- [x] Create Product Requirements Document (`docs/architecture/PRD.md`)
- [x] Create High-Level Design & Mermaid architecture/sequence diagrams (`docs/architecture/HLD.md`)
- [x] Create Low-Level Design (`docs/architecture/LLD.md`)
- [x] Create Architecture Decision Records (`docs/architecture/ADR.md`)
- [x] Create Database Design & ER diagrams (`docs/database/DATABASE_DESIGN.md`)
- [x] Create Kafka Event Contracts (`docs/events/KAFKA_EVENT_CONTRACTS.md`)
- [x] Create Implementation Roadmap & Risk Register (`docs/architecture/ROADMAP_AND_RISKS.md`)
- [x] User review and approval to proceed to Phase 1

## Phase 1 — Project Foundation
- [x] Create monorepo structure, parent `pom.xml`, Maven Wrapper, `.gitignore`, `.env.example`
- [x] Create `contracts/sentinel-event-contracts` module
- [x] Scaffold all 6 Spring Boot services with Actuator health checks
- [x] Scaffold Next.js 15 frontend (`frontend/sentinel-dashboard`)
- [x] Create profiled `docker-compose.yml` and Postgres 5-DB init script
- [x] Start `infra` profile and verify PostgreSQL, Kafka (KRaft), and Redis

## Phase 2 — Core Backend
- [x] Implement `auth-service` (JWT, RBAC, Refresh Tokens, Audit Log, Flyway, tests)
- [x] Implement `api-gateway` (Routing, JWT filter, CORS, Redis Rate Limiter)
- [x] Implement `telemetry-service` (Ingestion, Idempotency, Kafka Producer, Query APIs, Retention, tests)
- [x] Implement `observability-service` base (Service Registry, Topology CRUD, Kafka Consumer + DLT)

## Phase 3 — Observability Engine & Simulator
- [x] Implement 6 deterministic Java anomaly detectors + configurable rules
- [x] Implement Cross-Service Correlator + Anomaly Lifecycle
- [x] Build `simulator/telemetry-simulator` (5 services, seeded normal & failure scenarios)
- [x] Verify deterministic detection, correlation, and simulator unit tests (live E2E verified in Phase 7)

## Phase 4 — AI Diagnosis Engine
- [x] Integrate Spring AI + Google Gemini (`spring-ai-starter-model-google-genai`)
- [x] Implement Prompt Registry & Version Management
- [x] Implement 6 controlled `@Tool` callbacks
- [x] Implement structured output mapping, retry/failure handling, token/latency tracking
- [x] Write mocked unit & failure tests (6/6 passing; live Gemini verification gated by `GEMINI_API_KEY`)

## Phase 5 — Evaluation Engine
- [x] Seed Golden Evaluation Dataset (`SC-001`..`SC-012`)
- [x] Implement Track A deterministic Java evaluators
- [x] Implement Track B LLM-as-a-Judge evaluator
- [x] Implement Online Evaluation Pipeline & Engineer Feedback API
- [x] Implement Async Offline Evaluation Runner, Experiment Comparison & Regression Detection
- [x] Verify deterministic, LLM-judge, comparison, and regression unit tests (6/6 passing)

## Phase 6 — Frontend Dashboard
- [x] Auth screens & Overview Dashboard (`/login`, `/`)
- [x] Interactive Service Topology (`@xyflow/react`) & Service Details (`/topology`, `/services/[serviceName]`)
- [x] Telemetry Explorer (Logs, Metrics Recharts, Traces) (`/telemetry`)
- [x] Anomaly Explorer/Details & AI Diagnosis Details (`/anomalies`, `/anomalies/[id]`, `/diagnoses/[id]`)
- [x] Evaluation Dashboard, Dataset Management, Experiment Drill-down, Model/Prompt Comparison, Settings (`/evaluations/**`, `/settings`)

## Phase 7 — Integration & Reliability
- [x] End-to-end live verification across all 6 backend services + Postgres + Kafka + Redis
- [x] Fault-injection & idempotency tests (duplicates, malformed LLM output, provider outage, 401 security guard)
- [x] Dev launcher & E2E scripts (`scripts/start-dev.ps1`, `scripts/stop-dev.ps1`, `scripts/run-e2e-verify.ps1`)
- [x] Resolved runtime environment conflicts (JDK 21 resolution via `JAVA_HOME`, Docker Postgres on `:5434`)

## Phase 8 — Deployment & Release
- [x] Slim multi-stage Dockerfiles & Compose profiles validated (`infra`, `monitoring`, `full-stack`)
- [x] Prometheus, Grafana pre-provisioned dashboard & OpenTelemetry collector config
- [x] GitHub Actions CI/CD workflow (`.github/workflows/ci.yml`)
- [x] Final `README.md`, `CONTRIBUTING.md`, `DEPLOYMENT_GUIDE.md`, and `TROUBLESHOOTING.md`
