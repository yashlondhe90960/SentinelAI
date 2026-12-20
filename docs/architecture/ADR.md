# Architecture Decision Records (ADRs) — Sentinel AI

**Status:** Phase 0 — Initial Decisions (Awaiting Approval)

---

## ADR-001: Core Technology Stack & Verified Version Matrix
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Sentinel AI requires Java 21, Spring Boot, Spring Cloud Gateway, Spring AI with Google Gemini, Kafka, PostgreSQL, Redis, Flyway, and Testcontainers. Both Spring Boot 3.5.x (with Spring AI 1.1.x & Spring Cloud 2025.0.x) and Spring Boot 4.x (with Spring AI 2.x & Spring Cloud 2025.1.x) exist.
- **Decision:** Standardize on:
  - **Java 21** (local JDK `21.0.9`)
  - **Spring Boot `3.5.16`** (final GA release of the 3.5.x line)
  - **Spring Cloud `2025.0.3`** (*Northfields*, officially compatible with Spring Boot 3.5.x)
  - **Spring AI `1.1.5`** (GA on Maven Central, officially compatible with Spring Boot 3.5.x, includes `spring-ai-starter-model-google-genai`)
  - **Google Gemini** via `spring-ai-starter-model-google-genai` (default `gemini-2.5-flash`, configurable for `gemini-2.5-pro`)
  - **Next.js 15 / React 19 / TypeScript 5 / Tailwind CSS / shadcn/ui / Recharts / `@xyflow/react`**
- **Rationale:** The Boot 3.5.16 + Cloud 2025.0.5 + AI 1.1.5 matrix is 100% GA on Maven Central with zero snapshot/milestone repositories required and full compatibility across Flyway, Hibernate 6, Jackson 2, Spring Security 6, Resilience4j, OpenTelemetry, and Testcontainers.
- **Consequences:** Smooth, reproducible Maven builds with minimal third-party breaking changes. Upgrade path to Boot 4 / AI 2.x remains clean in the future.

---

## ADR-002: Dedicated `auth-service` vs. Embedding Auth in `api-gateway`
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Section 4.1 prohibits putting business logic in `api-gateway`, and `api-gateway` runs on reactive WebFlux (`spring-cloud-starter-gateway`), whereas user/role/refresh-token persistence uses JPA + Flyway.
- **Decision:** Create a lean, dedicated `auth-service` (port `8086`, owning `sentinel_auth` DB) responsible for user management, BCrypt hashing, JWT issuance, refresh token rotation, and security audit logging. `api-gateway` remains stateless and validates JWTs + rate limits only; downstream services also validate JWTs statelessly for defense in depth.
- **Consequences:** Preserves strict separation of concerns and database-per-service ownership, at the modest cost of one lightweight container (~150 MB RAM).

---

## ADR-003: Single Local PostgreSQL Instance with Isolated Databases per Service
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Running 5 separate PostgreSQL containers locally would waste ~1 GB+ of RAM on a 3.57 GB Docker VM, yet microservices must never share business tables.
- **Decision:** Run one `postgres:16-alpine` container locally with an initialization script that creates 5 separate databases and service-scoped credentials: `sentinel_auth`, `sentinel_telemetry`, `sentinel_observability`, `sentinel_diagnosis`, `sentinel_evaluation`. Each service manages its own Flyway migrations exclusively against its own database.
- **Consequences:** Zero cross-service table coupling (production-ready to split onto separate RDS/Cloud SQL instances without code changes) while keeping local RAM under 384 MB.

---

## ADR-004: Apache Kafka in KRaft Mode with Versioned JSON Event Envelopes & DLTs
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Running ZooKeeper + Kafka locally consumes >1 GB RAM. Event schemas must also evolve safely and handle poison pills without halting consumers.
- **Decision:** Use `apache/kafka:3.9.0` in **KRaft mode** (no ZooKeeper). Share a minimal pure-Java `sentinel-event-contracts` module defining `EventEnvelope<T>` (`eventId`, `eventType`, `eventVersion`, `timestamp`, `correlationId`, `producer`, `payload`). Configure Spring Kafka `DefaultErrorHandler` with exponential backoff (3 attempts) and `DeadLetterPublishingRecoverer` routing failed records to `<topic>.dlt`. Track processed `eventId`s per consumer group for idempotency.
- **Consequences:** Cuts messaging memory usage by >50%, eliminates ZooKeeper complexity, and guarantees resilient, traceable event processing.

---

## ADR-005: Deterministic Java Anomaly Detection Engine (No LLM in Detection Path)
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Using LLMs for raw metric anomaly detection is slow, expensive, non-deterministic, and prone to arithmetic errors.
- **Decision:** Implement all anomaly detection (static thresholds, rolling mean/std-dev, error rate, latency spikes, traffic deviation, consumer lag) and cross-service correlation scoring deterministically in Java inside `observability-service`. Invoke Gemini exclusively in `ai-diagnosis-service` (post-correlation) and `evaluation-service` (LLM-as-a-Judge).
- **Consequences:** Sub-second, deterministic, unit-testable anomaly detection with predictable compute cost.

---

## ADR-006: Controlled Spring AI `@Tool` Calling Over Direct Database Access
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** AI diagnosis needs supporting telemetry, topology, deployment history, and past diagnoses, but allowing an LLM to generate SQL or access databases directly is a severe security risk.
- **Decision:** Expose 6 bounded, read-only Spring AI `@Tool` methods in `ai-diagnosis-service` that validate all parameters and query `telemetry-service`, `observability-service`, and local diagnosis history via authenticated internal REST calls. Record every tool invocation in `model_executions`.
- **Consequences:** Safe, auditable, bounded evidence gathering with zero arbitrary code/SQL execution.

---

## ADR-007: Strict Separation of Deterministic vs. LLM-as-a-Judge Evaluation Metrics
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Blending code-verified checks (schema validity, hallucinated metric names) with subjective LLM judge scores into a single opaque number obscures real regressions.
- **Decision:** Persist and display deterministic evaluation metrics (`schemaValid`, `groundingScore`, `hallucinationCount`, `rootCauseMatch`, `affectedServicesF1`, `completenessScore`, `latencyMs`, `estimatedCostUsd`) separately from LLM-as-a-Judge scores (`judgeRelevance`, `judgeReasoning`, `judgeRecommendations`, `judgeClarity`, `judgeConfidence`). Never fabricate accuracy scores during online evaluation when ground truth is absent.
- **Consequences:** Transparent, trustworthy AI quality measurement and reliable automated regression gates.

---

## ADR-008: Local Memory & Disk Budgeting via Docker Compose Profiles
- **Date:** 2026-12-20
- **Status:** Proposed
- **Context:** Local environment audit revealed 8 GB host RAM, **3.57 GB Docker VM RAM**, and **4.2 GB free on `C:`** (66.5 GB free on `D:`).
- **Decision:** Partition `docker-compose.yml` into profiles (`infra`, `monitoring`, `full-stack`, `testing`), enforce explicit container memory limits, use Alpine/JRE-21 slim images, and configure bounded JVM heaps (`-Xms96m -Xmx224m -XX:+UseSerialGC`) in containers.
- **Consequences:** Prevents Docker OOM kills during development and CI while supporting full-stack containerized runs when requested.
