CREATE TABLE prompt_versions (
    id UUID PRIMARY KEY,
    prompt_key VARCHAR(100) NOT NULL,
    version VARCHAR(32) NOT NULL,
    role_type VARCHAR(32) NOT NULL,
    template_text TEXT NOT NULL,
    model_defaults_json TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (prompt_key, version)
);

CREATE TABLE model_executions (
    id UUID PRIMARY KEY,
    prompt_version_id UUID REFERENCES prompt_versions(id) ON DELETE SET NULL,
    model_name VARCHAR(100) NOT NULL,
    temperature DOUBLE PRECISION,
    input_tokens INT,
    output_tokens INT,
    latency_ms BIGINT NOT NULL,
    tool_calls_json TEXT,
    raw_response TEXT,
    execution_status VARCHAR(32) NOT NULL,
    error_message TEXT,
    executed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE diagnoses (
    id UUID PRIMARY KEY,
    anomaly_id UUID,
    correlation_group_id UUID,
    model_execution_id UUID REFERENCES model_executions(id) ON DELETE SET NULL,
    primary_service VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL,
    severity VARCHAR(32) NOT NULL,
    affected_services_json TEXT NOT NULL,
    missing_evidence_json TEXT NOT NULL,
    limitations_json TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE diagnosis_hypotheses (
    id UUID PRIMARY KEY,
    diagnosis_id UUID NOT NULL REFERENCES diagnoses(id) ON DELETE CASCADE,
    rank_order INT NOT NULL,
    cause TEXT NOT NULL,
    confidence DOUBLE PRECISION NOT NULL,
    evidence_refs_json TEXT NOT NULL
);

CREATE TABLE diagnosis_evidence (
    id UUID PRIMARY KEY,
    diagnosis_id UUID NOT NULL REFERENCES diagnoses(id) ON DELETE CASCADE,
    source_type VARCHAR(32) NOT NULL,
    service_name VARCHAR(128),
    evidence_text TEXT NOT NULL
);

CREATE TABLE diagnosis_recommendations (
    id UUID PRIMARY KEY,
    diagnosis_id UUID NOT NULL REFERENCES diagnoses(id) ON DELETE CASCADE,
    priority_order INT NOT NULL,
    step_text TEXT NOT NULL
);

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    consumer_group VARCHAR(128) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_diagnoses_anomaly_id ON diagnoses(anomaly_id);
CREATE INDEX idx_diagnoses_primary_svc ON diagnoses(primary_service, created_at DESC);

INSERT INTO prompt_versions (id, prompt_key, version, role_type, template_text, model_defaults_json, active, created_by) VALUES
(
    '22222222-2222-2222-2222-222222222201',
    'sentinel-diagnosis-system',
    'v1.0.0',
    'SYSTEM',
    'You are Sentinel AI, a Principal SRE and Distributed Systems Diagnostics Engine. STRICT GROUNDING RULES: 1) NEVER invent metric values, log messages, trace IDs, or service names not present in the supplied telemetry or tool outputs. 2) Distinguish confirmed facts from hypotheses. 3) If evidence is partial or ambiguous, explicitly populate missingEvidence and limitations and lower your hypothesis confidence rather than claiming certainty. 4) Confidence values are uncalibrated self-estimates between 0.0 and 1.0. 5) Always return strictly valid JSON matching the requested schema.',
    '{"model":"gemini-2.5-flash","temperature":0.2}',
    TRUE,
    'system'
),
(
    '22222222-2222-2222-2222-222222222202',
    'sentinel-diagnosis-user',
    'v1.0.0',
    'DIAGNOSIS',
    'Analyze the following distributed system incident and generate an evidence-backed root cause diagnosis.\n\nPrimary Service: {{primaryService}}\nEnvironment: {{environment}}\nCorrelation Rationale: {{rationale}}\nAffected Services Candidate List: {{affectedServices}}\n\nSupplied Telemetry & Topology Context:\n{{contextJson}}\n\n{{formatInstructions}}',
    '{"model":"gemini-2.5-flash","temperature":0.2}',
    TRUE,
    'system'
);
