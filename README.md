# Sentinel AI

> **"Understand failures. Discover root causes. Trust your AI."**

Sentinel AI is an Intelligent Observability, Distributed Systems Diagnosis, and AI Evaluation Platform built with Java 21, Spring Boot 3.5, Spring AI (Google Gemini), Apache Kafka (KRaft), PostgreSQL, Redis, and Next.js 15.

---

## Architecture Overview

- **API Gateway** (`:8080`) — Spring Cloud Gateway (WebFlux), JWT validation, CORS, Redis rate limiting.
- **Auth Service** (`:8086`) — Users, RBAC (`ADMIN`, `ENGINEER`, `VIEWER`), JWT & refresh tokens, audit log (`sentinel_auth`).
- **Telemetry Service** (`:8081`) — Log, Metric, Trace & Deployment ingestion, idempotency, Kafka producer, retention (`sentinel_telemetry`).
- **Observability Service** (`:8082`) — Service topology, 6 deterministic Java anomaly detectors, cross-service correlation (`sentinel_observability`).
- **AI Diagnosis Service** (`:8083`) — Spring AI + Google Gemini, structured outputs, controlled `@Tool` calling, prompt versioning (`sentinel_diagnosis`).
- **Evaluation Service** (`:8084`) — Golden datasets (`SC-001`..`SC-012`), deterministic evaluators, LLM-as-a-Judge, online & offline evaluation pipelines (`sentinel_evaluation`).
- **Telemetry Simulator** — Generates realistic normal and failure telemetry across 5 simulated microservices.
- **Sentinel Dashboard** (`:3000`) — Dark-first Next.js 15 + TypeScript + Tailwind + Recharts + React Flow dashboard.

---

## Quick Start (Local Infrastructure)

1. Copy environment template:
   ```bash
   cp .env.example .env
   ```
2. Start core infrastructure (PostgreSQL with 5 isolated DBs, Kafka KRaft, Redis):
   ```bash
   docker compose --profile infra up -d
   ```
3. Build and test backend modules:
   ```bash
   ./mvnw test
   ```
4. Run frontend dashboard:
   ```bash
   cd frontend/sentinel-dashboard
   npm install
   npm run dev
   ```

---

## Documentation

- [Product Requirements (PRD)](docs/architecture/PRD.md)
- [High-Level Design (HLD)](docs/architecture/HLD.md)
- [Low-Level Design (LLD)](docs/architecture/LLD.md)
- [Architecture Decision Records (ADRs)](docs/architecture/ADR.md)
- [Database Design](docs/database/DATABASE_DESIGN.md)
- [Kafka Event Contracts](docs/events/KAFKA_EVENT_CONTRACTS.md)
- [Roadmap & Risks](docs/architecture/ROADMAP_AND_RISKS.md)
- [Development Status](DEVELOPMENT_STATUS.md)
