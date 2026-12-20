# High-Level Design (HLD) — Sentinel AI

**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)

---

## 1. System Architecture Overview

Sentinel AI is designed as an event-driven microservices platform with strict service boundaries, independent database ownership, and a clear separation between:
- **Synchronous REST APIs** (external ingestion, UI queries, authentication, management operations), and
- **Asynchronous Kafka Event Streams** (high-throughput telemetry pipeline, anomaly propagation, AI diagnosis orchestration, and online/offline evaluation triggers).

```mermaid
flowchart TB
    subgraph External["External Clients & Sources"]
        UI["Next.js Dashboard\n(sentinel-dashboard :3000)"]
        SIM["Telemetry Simulator\n(CLI / HTTP Client)"]
    end

    subgraph Edge["Edge Layer"]
        GW["API Gateway\n(Spring Cloud Gateway :8080)\nJWT Validation • CORS • Redis Rate Limit"]
    end

    subgraph CoreServices["Backend Microservices (Java 21 / Spring Boot 3.5.16)"]
        AUTH["Auth Service (:8086)\nUsers • RBAC • JWT • Audit"]
        TEL["Telemetry Service (:8081)\nLogs • Metrics • Traces • Retention"]
        OBS["Observability Service (:8082)\nTopology • Anomaly Engine • Correlation"]
        AI["AI Diagnosis Service (:8083)\nSpring AI • Gemini • Tools • Prompts"]
        EVAL["Evaluation Service (:8084)\nGolden Datasets • Det. & LLM Evaluators"]
    end

    subgraph Messaging["Event Streaming"]
        KAFKA[("Apache Kafka (KRaft :9092)\nTopics + Retry + DLTs")]
    end

    subgraph Data["Data & Cache Layer"]
        PG[("PostgreSQL 16\n5 Isolated Databases")]
        REDIS[("Redis 7\nRate Limit • Windows • Cache")]
    end

    subgraph ExternalAI["External LLM Provider"]
        GEMINI["Google Gemini API\n(gemini-2.5-flash / pro)"]
    end

    subgraph PlatformObs["Sentinel AI Self-Observability"]
        PROM["Prometheus (:9090)"]
        GRAF["Grafana (:3001)"]
        OTEL["OpenTelemetry Collector"]
    end

    UI -->|HTTPS/REST + JWT| GW
    SIM -->|REST + API/JWT| GW

    GW -->|/api/v1/auth/**| AUTH
    GW -->|/api/v1/telemetry/**| TEL
    GW -->|/api/v1/services/**, /anomalies/**| OBS
    GW -->|/api/v1/diagnoses/**, /prompts/**| AI
    GW -->|/api/v1/evaluations/**, /datasets/**| EVAL

    GW -.-> REDIS
    AUTH --> PG
    TEL --> PG
    OBS --> PG
    OBS -.-> REDIS
    AI --> PG
    EVAL --> PG

    TEL -->|telemetry.ingested| KAFKA
    KAFKA -->|telemetry.ingested| OBS
    OBS -->|anomaly.detected / anomaly.correlated| KAFKA
    KAFKA -->|anomaly.correlated / diagnosis.requested| AI
    AI -->|Read-only Tool REST calls| TEL
    AI -->|Read-only Tool REST calls| OBS
    AI -->|Spring AI ChatClient| GEMINI
    AI -->|diagnosis.completed| KAFKA
    KAFKA -->|diagnosis.completed| EVAL
    EVAL -->|LLM-as-a-Judge| GEMINI
    EVAL -->|evaluation.completed| KAFKA

    CoreServices -.->|/actuator/prometheus| PROM
    PROM --> GRAF
    CoreServices -.->|OTLP Traces| OTEL
```

---

## 2. Service Responsibility Matrix

| Service | Port | Owned DB | Primary Responsibility |
| :--- | :--- | :--- | :--- |
| **API Gateway** (`api-gateway`) | `8080` | None (uses Redis) | Single entry point, routing, JWT signature/claim validation, CORS, Redis-backed rate limiting, correlation ID injection. Zero business logic. |
| **Auth Service** (`auth-service`) | `8086` | `sentinel_auth` | User registration/login, BCrypt password hashing, JWT access + refresh token lifecycle, RBAC roles (`ADMIN`, `ENGINEER`, `VIEWER`), security audit log. |
| **Telemetry Service** (`telemetry-service`) | `8081` | `sentinel_telemetry` | Ingest & validate logs/metrics/traces, enforce `eventId` idempotency, persist records with retention/rollup policies, publish `telemetry.ingested`, expose query APIs. |
| **Observability Service** (`observability-service`) | `8082` | `sentinel_observability` | Maintain service registry & dependency topology, run deterministic Java anomaly detection, correlate cross-service anomalies, manage anomaly lifecycle, publish anomaly events. |
| **AI Diagnosis Service** (`ai-diagnosis-service`) | `8083` | `sentinel_diagnosis` | Consume correlated anomalies, invoke Spring AI `ChatClient` + Gemini with controlled `@Tool` callbacks, manage versioned prompts, persist structured diagnoses & execution telemetry, publish `diagnosis.completed`. |
| **Evaluation Service** (`evaluation-service`) | `8084` | `sentinel_evaluation` | Manage golden datasets, execute deterministic & LLM-as-a-Judge evaluators, run online & async offline evaluation pipelines, detect regressions, compare experiments, store engineer feedback. |
| **Telemetry Simulator** (`telemetry-simulator`) | CLI | None | Generate deterministic normal and failure telemetry streams for 5 simulated services via `api-gateway` -> `telemetry-service` REST APIs. |
| **Sentinel Dashboard** (`sentinel-dashboard`) | `3000` | None | Dark-first Next.js 15 TypeScript UI for observability, topology visualization, AI diagnosis inspection, and evaluation analytics. |

---

## 3. Communication Patterns & Rationale

| Interaction | Pattern | Protocol / Mechanism | Rationale |
| :--- | :--- | :--- | :--- |
| Simulator -> Telemetry Service | Sync | REST (`POST /api/v1/telemetry/...`) | Immediate validation feedback (`202 Accepted` / `400 Bad Request`) and idempotency status. |
| Telemetry -> Observability | Async | Kafka (`telemetry.ingested`) | Decouples high-volume ingestion from anomaly computation; supports backpressure and independent scaling. |
| Observability -> AI Diagnosis | Async | Kafka (`anomaly.correlated`) | LLM inference takes 1–10s; async eventing prevents blocking anomaly detection and allows retries/DLT. |
| AI Diagnosis Tools -> Telemetry / Observability | Sync | Internal REST (`RestClient` with service token) | On-demand, read-only, bounded evidence retrieval during Gemini tool-calling turns. Avoids shared DB access. |
| AI Diagnosis -> Evaluation | Async | Kafka (`diagnosis.completed`) | Online evaluation runs independently without adding latency to diagnosis delivery. |
| Offline Evaluation -> AI Diagnosis | Sync / Async | REST internal diagnosis endpoint (or direct `diagnosis-request` orchestration) | Allows evaluating arbitrary model/prompt/temperature overrides against synthetic golden-dataset telemetry without polluting production observability tables. |
| Dashboard -> Backend | Sync | REST via API Gateway | Request/response UX for queries, mutations, and polling async evaluation runs. |

---

## 4. End-to-End Sequence Flows

### 4.1 Incident-to-Diagnosis-to-Online-Evaluation Flow

```mermaid
sequenceDiagram
    autonumber
    participant SIM as Telemetry Simulator
    participant GW as API Gateway
    participant TEL as Telemetry Service
    participant K as Kafka
    participant OBS as Observability Service
    participant AI as AI Diagnosis Service
    participant GEM as Google Gemini
    participant EVAL as Evaluation Service

    SIM->>GW: POST /api/v1/telemetry/batch
    GW->>TEL: Forward (Rate-limited, Auth verified)
    TEL->>TEL: Validate + Deduplicate (eventId) + Persist
    TEL->>K: Publish telemetry.ingested
    TEL-->>SIM: 202 Accepted

    K->>OBS: Consume telemetry.ingested
    OBS->>OBS: Update sliding windows (Redis/In-Memory)
    OBS->>OBS: Deterministic Anomaly Detection
    OBS->>K: Publish anomaly.detected
    OBS->>OBS: Cross-Service Correlation (Topology + Trace + Window)
    OBS->>K: Publish anomaly.correlated

    K->>AI: Consume anomaly.correlated
    AI->>OBS: Tool: getServiceDependencies / getRelatedAnomalies
    AI->>TEL: Tool: getServiceMetrics / getRecentLogs
    AI->>GEM: Spring AI ChatClient (Versioned Prompt + Tools + Structured Schema)
    GEM-->>AI: Structured Diagnosis JSON + Usage Metadata
    AI->>AI: Validate Schema + Persist Diagnosis & ModelExecution
    AI->>K: Publish diagnosis.completed

    K->>EVAL: Consume diagnosis.completed
    EVAL->>EVAL: Run Deterministic Evaluators (Schema, Grounding, Hallucination, Limits)
    EVAL->>GEM: Run LLM-as-a-Judge (Versioned Judge Prompt, if enabled)
    GEM-->>EVAL: Structured Judge Scores
    EVAL->>EVAL: Persist Online EvaluationResult
    EVAL->>K: Publish evaluation.completed
```

---

## 5. Security Architecture

- **Authentication:** `auth-service` issues short-lived JWT Access Tokens (15 min, signed with HMAC-SHA256 using an environment-injected secret `JWT_SECRET`, minimum 256-bit) and opaque Refresh Tokens stored hashed in `sentinel_auth` (revocable via Redis blocklist / DB flag).
- **Gateway Enforcement:** `api-gateway` validates JWT signature and expiration on all non-public routes (`/api/v1/auth/login`, `/api/v1/auth/register`, `/api/v1/auth/refresh`, `/actuator/health` are public) and forwards authenticated identity headers (`X-User-Id`, `X-User-Roles`) plus the original `Authorization` bearer token.
- **Defense in Depth:** Every downstream microservice configures Spring Security as a stateless JWT resource validator and enforces method-level RBAC (`@PreAuthorize("hasRole('ADMIN')")`, etc.).
- **Service-to-Service Calls:** Internal tool calls from `ai-diagnosis-service` and `evaluation-service` use a dedicated internal service bearer token (`INTERNAL_SERVICE_TOKEN` or signed service JWT with `ROLE_SERVICE`) so internal endpoints are never open.
- **Secrets Management:** All secrets (`GEMINI_API_KEY`, `JWT_SECRET`, `POSTGRES_PASSWORD`, `REDIS_PASSWORD`) are injected exclusively via environment variables (`.env` locally, gitignored; `.env.example` committed). Frontend never receives `GEMINI_API_KEY`.

---

## 6. Self-Observability (Monitoring Sentinel AI Itself)

To avoid conflating customer telemetry with Sentinel AI's own operational telemetry:
- Customer telemetry is ingested via `/api/v1/telemetry/**` and stored in `sentinel_telemetry`.
- Sentinel AI's own metrics are scraped by Prometheus from `/actuator/prometheus` on every backend service (JVM heap, GC, HTTP latency, Kafka consumer lag, Spring AI token/latency custom Micrometer meters).
- Sentinel AI's own logs are emitted as structured JSON (`logstash-logback-encoder`) with `traceId`, `spanId`, `correlationId`, and `serviceName`.
- Sentinel AI's own distributed traces use Micrometer Tracing + OpenTelemetry OTLP exporter.

---

## 7. Local Infrastructure & Resource Architecture

Because the local workstation has **8 GB host RAM** and **~3.57 GB Docker VM RAM**, the Docker Compose architecture is explicitly engineered for memory efficiency:
- **Kafka in KRaft mode** (`apache/kafka:3.9.0`, single broker, `KAFKA_HEAP_OPTS="-Xmx384m -Xms256m"`) — removes ZooKeeper entirely.
- **PostgreSQL 16 Alpine** (`mem_limit: 384m`) with an init script creating all 5 isolated databases (`sentinel_auth`, `sentinel_telemetry`, `sentinel_observability`, `sentinel_diagnosis`, `sentinel_evaluation`).
- **Redis 7 Alpine** (`mem_limit: 128m`, `--maxmemory 96mb --maxmemory-policy allkeys-lru`).
- **Docker Compose Profiles:**
  - `infra` (default dev): Postgres + Kafka + Redis (~900 MB total) — ideal while running individual Spring Boot services and Next.js natively via Maven/Node.
  - `monitoring`: Prometheus + Grafana (~400 MB).
  - `full-stack`: All 6 Java microservices (each bounded with `JAVA_TOOL_OPTIONS="-Xms96m -Xmx224m -XX:+UseSerialGC"`) + Next.js frontend + `infra`.
  - `testing`: Ephemeral tmpfs-backed infra for fast CI/integration verification.
