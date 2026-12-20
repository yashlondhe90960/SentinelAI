# Database Design — Sentinel AI

**Status:** Phase 0 — Architecture & Planning (Awaiting Approval)  
**Engine:** PostgreSQL 16 (5 isolated databases on a single local container; Flyway migrations per service; zero cross-service table sharing).

---

## 1. Database Ownership Overview

| Database | Owning Service | Migration Path |
| :--- | :--- | :--- |
| `sentinel_auth` | `auth-service` | `services/auth-service/src/main/resources/db/migration` |
| `sentinel_telemetry` | `telemetry-service` | `services/telemetry-service/src/main/resources/db/migration` |
| `sentinel_observability` | `observability-service` | `services/observability-service/src/main/resources/db/migration` |
| `sentinel_diagnosis` | `ai-diagnosis-service` | `services/ai-diagnosis-service/src/main/resources/db/migration` |
| `sentinel_evaluation` | `evaluation-service` | `services/evaluation-service/src/main/resources/db/migration` |

---

## 2. `sentinel_auth` (Auth Service)

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    users ||--o{ refresh_tokens : owns
    users ||--o{ audit_logs : triggers

    users {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        boolean enabled
        timestamptz created_at
        timestamptz updated_at
    }
    roles {
        smallserial id PK
        varchar name UK "ADMIN | ENGINEER | VIEWER"
    }
    user_roles {
        uuid user_id PK,FK
        smallint role_id PK,FK
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        boolean revoked
        timestamptz created_at
    }
    audit_logs {
        uuid id PK
        uuid actor_user_id FK
        varchar action
        varchar resource_type
        varchar resource_id
        jsonb details_json
        timestamptz created_at
    }
```

**Key Indexes:** `idx_users_email`, `idx_refresh_tokens_user_id`, `idx_audit_logs_created_at (created_at DESC)`.

---

## 3. `sentinel_telemetry` (Telemetry Service)

```mermaid
erDiagram
    telemetry_events ||--o| log_records : stores
    telemetry_events ||--o| metric_records : stores
    telemetry_events ||--o| trace_records : stores

    telemetry_events {
        uuid id PK
        uuid event_id UK "Idempotency key"
        varchar telemetry_type "LOG | METRIC | TRACE"
        varchar service_name
        varchar environment
        varchar correlation_id
        timestamptz event_timestamp
        timestamptz ingested_at
    }
    log_records {
        uuid id PK
        uuid telemetry_event_id FK
        varchar service_name
        varchar environment
        varchar log_level "DEBUG|INFO|WARN|ERROR|FATAL"
        text message
        varchar trace_id
        varchar span_id
        varchar correlation_id
        jsonb metadata_json
        timestamptz event_timestamp
    }
    metric_records {
        uuid id PK
        uuid telemetry_event_id FK
        varchar service_name
        varchar environment
        varchar metric_name
        double metric_value
        varchar unit
        jsonb tags_json
        timestamptz event_timestamp
    }
    metric_rollups_hourly {
        bigserial id PK
        varchar service_name
        varchar environment
        varchar metric_name
        timestamptz bucket_hour
        double min_val
        double max_val
        double avg_val
        double p95_val
        bigint sample_count
    }
    trace_records {
        uuid id PK
        uuid telemetry_event_id FK
        varchar trace_id
        varchar span_id
        varchar parent_span_id
        varchar service_name
        varchar environment
        varchar operation_name
        timestamptz start_time
        bigint duration_ms
        varchar status "OK | ERROR | TIMEOUT"
        varchar correlation_id
    }
    deployment_events {
        uuid id PK
        varchar service_name
        varchar environment
        varchar version
        varchar deployed_by
        jsonb metadata_json
        timestamptz deployed_at
    }
```

**Key Indexes:**
- `idx_telemetry_events_event_id` (UNIQUE)
- `idx_log_records_svc_env_ts (service_name, environment, event_timestamp DESC)`
- `idx_log_records_trace_id (trace_id)`
- `idx_metric_records_svc_name_ts (service_name, metric_name, event_timestamp DESC)`
- `idx_metric_rollups_unique UNIQUE (service_name, environment, metric_name, bucket_hour)`
- `idx_trace_records_trace_id (trace_id)` & `idx_trace_records_svc_ts (service_name, start_time DESC)`

**Retention Policy:** Raw `log_records`, `metric_records`, `trace_records` purged after `RETENTION_DAYS` (default 7d). Hourly rollups retained for 90d.

---

## 4. `sentinel_observability` (Observability Service)

```mermaid
erDiagram
    service_nodes ||--o{ service_dependencies : source
    service_nodes ||--o{ service_dependencies : target
    service_nodes ||--o{ anomalies : experiences
    correlation_groups ||--o{ anomalies : groups

    service_nodes {
        uuid id PK
        varchar service_name UK
        varchar environment
        varchar service_type "API | SERVICE | DATABASE | CACHE | BROKER"
        varchar health_status "HEALTHY | DEGRADED | DOWN | UNKNOWN"
        varchar owner_team
        timestamptz last_seen_at
        timestamptz created_at
    }
    service_dependencies {
        uuid id PK
        uuid source_service_id FK
        uuid target_service_id FK
        varchar dependency_type "SYNC_HTTP | ASYNC_KAFKA | DB | CACHE"
        varchar status "ACTIVE | DEGRADED | BROKEN"
        timestamptz created_at
    }
    anomaly_rules {
        uuid id PK
        varchar service_name
        varchar metric_name
        varchar rule_type "STATIC | ROLLING_ZSCORE | ERROR_RATE | LATENCY_SPIKE | TRAFFIC_DEV | CONSUMER_LAG"
        double warning_threshold
        double critical_threshold
        int window_minutes
        int min_samples
        boolean enabled
    }
    correlation_groups {
        uuid id PK
        varchar correlation_key
        varchar candidate_root_service
        jsonb affected_services_json
        double correlation_score
        text rationale
        varchar status "OPEN | DIAGNOSED | RESOLVED"
        timestamptz window_start
        timestamptz window_end
        timestamptz created_at
    }
    anomalies {
        uuid id PK
        uuid service_node_id FK
        uuid correlation_group_id FK
        varchar service_name
        varchar environment
        varchar anomaly_type
        varchar metric_name
        double observed_value
        double baseline_value
        varchar severity "LOW | MEDIUM | HIGH | CRITICAL"
        varchar lifecycle_status "DETECTED | INVESTIGATING | DIAGNOSED | RESOLVED"
        varchar trace_id
        varchar correlation_id
        jsonb context_json
        timestamptz detected_at
        timestamptz resolved_at
    }
    processed_events {
        uuid event_id PK
        varchar consumer_group
        timestamptz processed_at
    }
```

**Key Indexes:** `idx_anomalies_svc_status_ts (service_name, lifecycle_status, detected_at DESC)`, `idx_anomalies_corr_group (correlation_group_id)`, `idx_service_deps_unique UNIQUE (source_service_id, target_service_id, dependency_type)`.

---

## 5. `sentinel_diagnosis` (AI Diagnosis Service)

```mermaid
erDiagram
    prompt_versions ||--o{ model_executions : used_by
    diagnoses ||--o{ diagnosis_hypotheses : contains
    diagnoses ||--o{ diagnosis_evidence : cites
    diagnoses ||--o{ diagnosis_recommendations : suggests
    diagnoses ||--|| model_executions : produced_by

    prompt_versions {
        uuid id PK
        varchar prompt_key
        varchar version
        varchar role_type "SYSTEM | DIAGNOSIS"
        text template_text
        jsonb model_defaults_json
        boolean active
        varchar created_by
        timestamptz created_at
    }
    model_executions {
        uuid id PK
        uuid prompt_version_id FK
        varchar model_name
        double temperature
        int input_tokens
        int output_tokens
        bigint latency_ms
        jsonb tool_calls_json
        text raw_response
        varchar execution_status "SUCCESS | FAILED_VALIDATION | FAILED_PROVIDER"
        text error_message
        timestamptz executed_at
    }
    diagnoses {
        uuid id PK
        uuid anomaly_id
        uuid correlation_group_id
        uuid model_execution_id FK
        varchar primary_service
        text summary
        varchar severity "LOW | MEDIUM | HIGH | CRITICAL"
        jsonb affected_services_json
        jsonb missing_evidence_json
        jsonb limitations_json
        varchar status "COMPLETED | FAILED_VALIDATION | FAILED_PROVIDER"
        timestamptz created_at
    }
    diagnosis_hypotheses {
        uuid id PK
        uuid diagnosis_id FK
        int rank_order
        text cause
        double confidence "Uncalibrated model self-estimate 0..1"
        jsonb evidence_refs_json
    }
    diagnosis_evidence {
        uuid id PK
        uuid diagnosis_id FK
        varchar source_type "LOG | METRIC | TRACE | TOPOLOGY | DEPLOYMENT"
        varchar service_name
        text evidence_text
    }
    diagnosis_recommendations {
        uuid id PK
        uuid diagnosis_id FK
        int priority_order
        text step_text
    }
    processed_events {
        uuid event_id PK
        varchar consumer_group
        timestamptz processed_at
    }
```

**Key Indexes:** `idx_prompt_versions_key_ver UNIQUE (prompt_key, version)`, `idx_diagnoses_anomaly_id (anomaly_id)`, `idx_diagnoses_created_at (created_at DESC)`.

---

## 6. `sentinel_evaluation` (Evaluation Service)

```mermaid
erDiagram
    evaluation_datasets ||--o{ evaluation_cases : contains
    evaluation_datasets ||--o{ evaluation_runs : evaluated_in
    evaluation_runs ||--o{ evaluation_results : produces
    evaluation_cases ||--o{ evaluation_results : tested_by
    evaluation_results ||--o{ evaluation_feedback : receives

    evaluation_datasets {
        uuid id PK
        varchar name UK
        varchar version
        text description
        varchar created_by
        timestamptz created_at
    }
    evaluation_cases {
        uuid id PK
        uuid dataset_id FK
        varchar scenario_code UK "SC-001 .. SC-012"
        varchar title
        text description
        jsonb input_telemetry_json
        jsonb service_topology_json
        text expected_root_cause
        jsonb root_cause_aliases_json
        jsonb expected_evidence_json
        jsonb expected_affected_services_json
        jsonb acceptable_recommendations_json
        jsonb metadata_json
    }
    evaluation_runs {
        uuid id PK
        uuid dataset_id FK "NULL for ONLINE mode"
        varchar run_mode "OFFLINE | ONLINE"
        varchar target_model
        varchar diagnosis_prompt_version
        double temperature
        boolean tools_enabled
        int repetitions
        varchar judge_model
        varchar judge_prompt_version
        varchar status "PENDING | RUNNING | COMPLETED | FAILED"
        boolean regression_detected
        jsonb aggregate_metrics_json
        jsonb regression_report_json
        timestamptz started_at
        timestamptz completed_at
    }
    evaluation_results {
        uuid id PK
        uuid run_id FK
        uuid case_id FK "NULL for ONLINE mode"
        uuid diagnosis_id
        int repetition_index
        boolean schema_valid
        double root_cause_accuracy "NULL if no ground truth"
        double evidence_grounding_score
        int hallucination_count
        double affected_services_f1 "NULL if no ground truth"
        double completeness_score
        bigint latency_ms
        int input_tokens
        int output_tokens
        numeric estimated_cost_usd
        double judge_relevance
        double judge_reasoning
        double judge_recommendation_quality
        double judge_clarity
        double judge_confidence
        jsonb judge_details_json
        jsonb deterministic_details_json
        timestamptz evaluated_at
    }
    evaluation_feedback {
        uuid id PK
        uuid evaluation_result_id FK
        uuid diagnosis_id
        uuid reviewer_user_id
        boolean diagnosis_accurate
        text confirmed_root_cause
        int usefulness_rating "1..5"
        text notes
        timestamptz created_at
    }
    model_pricing {
        uuid id PK
        varchar model_name UK
        numeric input_price_per_1m_tokens
        numeric output_price_per_1m_tokens
        timestamptz updated_at
    }
    processed_events {
        uuid event_id PK
        varchar consumer_group
        timestamptz processed_at
    }
```

**Key Indexes:** `idx_eval_cases_dataset (dataset_id)`, `idx_eval_runs_status_started (status, started_at DESC)`, `idx_eval_results_run_id (run_id)`, `idx_eval_results_diagnosis_id (diagnosis_id)`.
