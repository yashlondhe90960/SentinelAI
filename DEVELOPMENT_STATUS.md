# Sentinel AI — Development Status

**Current Phase:** Phase 5 — Evaluation Engine (Completed)  
**Last Updated:** 2026-12-20

---

## Phase Progress

| Phase | Name | Status | Notes |
| :---: | :--- | :--- | :--- |
| **0** | Discovery & Architecture | **Completed** | PRD, HLD, LLD, ADRs, DB Design, Kafka Contracts, Roadmap & Risks. |
| **1** | Project Foundation | **Completed** | Monorepo, Maven Wrapper, Next.js 15 scaffold, Docker Compose `infra` verified. |
| **2** | Core Backend | **Completed** | `auth-service`, `api-gateway`, `telemetry-service`, `observability-service` base + Flyway migrations. |
| **3** | Observability Engine | **Completed** | 6 deterministic Java anomaly detectors, evidence-scored `CrossServiceCorrelator`, anomaly lifecycle, 5-service `telemetry-simulator`. |
| **4** | AI Diagnosis Engine | **Completed** | Spring AI + Google Gemini, versioned prompts, 6 controlled `@Tool` callbacks, structured output & repair retry, failure handling. |
| **5** | Evaluation Engine | **Completed** | Flyway schema with seeded 12-scenario Golden Dataset (`SC-001`..`SC-012`) & configurable `model_pricing`; Track A deterministic Java evaluators (schema, grounding, hallucination, ground-truth accuracy, F1, completeness, limits/cost — never fabricates online accuracy); Track B versioned LLM-as-a-Judge (`judge-v1.0.0`); Online (`diagnosis.completed` -> `evaluation.completed`) & Async Offline evaluation pipelines; experiment comparison, regression detection, and human feedback API. All 9 modules build and 32/32 tests pass. |
| **6** | Frontend | Ready Next | Full 13-page dark-first Next.js 15 dashboard (Auth, Overview, React Flow Topology, Telemetry Explorer + Recharts, Anomalies, AI Diagnosis, Evaluation Dashboard, Datasets, Experiment Drill-down, Comparison, Settings). |
| **7** | Integration & Reliability | Pending | — |
| **8** | Deployment & Release | Pending | — |
