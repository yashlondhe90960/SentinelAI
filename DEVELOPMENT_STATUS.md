# Sentinel AI — Development Status

**Current Phase:** Phase 4 — AI Diagnosis Engine (Completed)  
**Last Updated:** 2026-12-20

---

## Phase Progress

| Phase | Name | Status | Notes |
| :---: | :--- | :--- | :--- |
| **0** | Discovery & Architecture | **Completed** | PRD, HLD, LLD, ADRs, DB Design, Kafka Contracts, Roadmap & Risks. |
| **1** | Project Foundation | **Completed** | Monorepo, Maven Wrapper, Next.js 15 scaffold, Docker Compose `infra` verified. |
| **2** | Core Backend | **Completed** | `auth-service`, `api-gateway`, `telemetry-service`, `observability-service` base + Flyway migrations. |
| **3** | Observability Engine | **Completed** | 6 deterministic Java anomaly detectors, evidence-scored `CrossServiceCorrelator`, anomaly lifecycle, 5-service `telemetry-simulator`. |
| **4** | AI Diagnosis Engine | **Completed** | Spring AI `ChatClient` + Google Gemini (`spring-ai-starter-model-google-genai`), Flyway schema with seeded versioned `SYSTEM`/`DIAGNOSIS` prompts, 6 controlled validated `@Tool` callbacks, `BeanOutputConverter` + Jakarta Validation + 1-shot schema-repair retry, provider failure handling, token/latency recording, `anomaly.correlated` consumer + `diagnosis.completed` publisher, and `/internal/v1/diagnose-scenario`. All 9 modules build and 26/26 tests pass. |
| **5** | Evaluation Engine | Ready Next | Golden datasets (`SC-001`..`SC-012`), Track A deterministic evaluators, Track B LLM-as-a-Judge, online & offline evaluation pipelines, comparison & regression detection. |
| **6** | Frontend | Pending | — |
| **7** | Integration & Reliability | Pending | — |
| **8** | Deployment & Release | Pending | — |
