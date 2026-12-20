# Sentinel AI

> **"Understand failures. Discover root causes. Trust your AI."**

Sentinel AI is an end-to-end **Intelligent Observability, Distributed Systems Diagnosis, and AI Evaluation Platform** built with **Java 21**, **Spring Boot 3.5.16**, **Spring Cloud 2025.0.3**, **Spring AI 1.1.5 (Google Gemini)**, **Apache Kafka (KRaft)**, **PostgreSQL 16**, **Redis 7**, and **Next.js 15**.

---

## Core Capabilities

1. **Deterministic Observability (`telemetry-service` + `observability-service`)**
   - Single & batch ingestion for `LOG`, `METRIC`, `TRACE`, and `DEPLOYMENT` events with `eventId` idempotency and retention cleanup.
   - 6 pure-Java deterministic anomaly detectors (`STATIC_THRESHOLD`, `ROLLING_ZSCORE`, `ERROR_RATE`, `LATENCY_SPIKE`, `TRAFFIC_DEV`, `CONSUMER_LAG`).
   - Evidence-scored Cross-Service Correlator (requires trace/correlation ID and/or topology path; never asserts causality from temporal proximity alone).
2. **Evidence-Backed AI Diagnosis (`ai-diagnosis-service`)**
   - Spring AI `ChatClient` + Google Gemini (`spring-ai-starter-model-google-genai`) with structured DTO mapping, Bean Validation, 1-shot schema-repair retry, and graceful `FAILED_VALIDATION` / `FAILED_PROVIDER` handling.
   - 6 controlled, validated `@Tool` callbacks (`getServiceMetrics`, `getRecentLogs`, `getServiceDependencies`, `getRecentDeployments`, `getRelatedAnomalies`, `getHistoricalDiagnoses`).
   - Versioned prompt registry (`SYSTEM` & `DIAGNOSIS`) and full token/latency execution tracking.
3. **First-Class AI Evaluation Platform (`evaluation-service`)**
   - Seeded 12-scenario **Golden Evaluation Dataset (`SC-001`..`SC-012`)** including edge cases (`SC-011` insufficient evidence, `SC-012` concurrent unrelated warning).
   - **Track A (Deterministic Java Evaluators):** schema validity, evidence grounding, hallucination detection, ground-truth accuracy & affected-service F1 (strictly `null` online when ground truth is absent), completeness, latency/token limits, and configurable USD cost estimation.
   - **Track B (Versioned LLM-as-a-Judge):** qualitative scoring (`judge-v1.0.0`) kept strictly separate from deterministic scores.
   - Online Kafka evaluation (`diagnosis.completed` -> `evaluation.completed`), async offline benchmark runner, side-by-side experiment comparison, regression detection, and human feedback API.
4. **Dark-First Next.js 15 Dashboard (`frontend/sentinel-dashboard`)**
   - All 13 views: Login, Overview, Interactive Service Topology (`@xyflow/react`), Service Details, Telemetry Explorer (Recharts), Anomalies, Anomaly Details, AI Diagnosis Details (with uncalibrated confidence disclaimer), Evaluation Dashboard, Golden Datasets, Experiment Drill-down, Model/Prompt Comparison, and Settings.

---

## Quick Start (Local Development — Windows PowerShell)

### 1. Configure Environment
```powershell
Copy-Item .env.example .env
# Edit .env and set GEMINI_API_KEY (optional for deterministic flows & automated tests)
```

### 2. Start Backend & Core Infrastructure (1 Command)
```powershell
.\scripts\start-dev.ps1
```
This loads `.env`, brings up PostgreSQL (`:5434`, 5 isolated databases), Redis (`:6379`), and Kafka KRaft (`:9092`), launches all 6 Spring Boot microservices with bounded memory, runs Flyway migrations, and waits until all `/actuator/health` endpoints report `UP`.

### 3. Start the Dashboard
```powershell
cd frontend\sentinel-dashboard
npm install
npm run dev
```
Open **http://localhost:3000/login** and sign in with a seeded dev account:
- `admin@sentinel.local` / `Admin123!` (`ADMIN`)
- `engineer@sentinel.local` / `Engineer123!` (`ENGINEER`)
- `viewer@sentinel.local` / `Viewer123!` (`VIEWER`)

### 4. Run Demo Failure Scenarios & Live E2E Verification
```powershell
# Run automated live E2E verification across all 6 services
.\scripts\run-e2e-verify.ps1

# Inject a cascading failure with the 5-service Telemetry Simulator
.\mvnw.cmd -pl simulator/telemetry-simulator exec:java -Dexec.mainClass="com.sentinel.simulator.TelemetrySimulatorApp" -Dexec.args="--scenario=cascading-failure --ticks=5 --seed=42"
```

### 5. Stop Services Cleanly
```powershell
.\scripts\stop-dev.ps1
```

---

## Automated Tests (No Gemini Key Required)

```powershell
# Backend: 9 Maven modules, 34 unit/resilience tests
.\mvnw.cmd test

# Frontend: TypeScript, ESLint, Next.js production build
cd frontend\sentinel-dashboard && npm run build
```

---

## Documentation Index

- [PRD](docs/architecture/PRD.md) · [HLD](docs/architecture/HLD.md) · [LLD](docs/architecture/LLD.md) · [ADRs](docs/architecture/ADR.md)
- [Database Design](docs/database/DATABASE_DESIGN.md) · [Kafka Event Contracts](docs/events/KAFKA_EVENT_CONTRACTS.md)
- [Deployment Guide](docs/deployment/DEPLOYMENT_GUIDE.md) · [Troubleshooting](docs/deployment/TROUBLESHOOTING.md)
- [Development Status](DEVELOPMENT_STATUS.md) · [Task Checklist](TASKS.md)
