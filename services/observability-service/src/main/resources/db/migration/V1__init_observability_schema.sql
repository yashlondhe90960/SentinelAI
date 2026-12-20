CREATE TABLE service_nodes (
    id UUID PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL UNIQUE,
    environment VARCHAR(64) NOT NULL DEFAULT 'prod',
    service_type VARCHAR(32) NOT NULL DEFAULT 'SERVICE',
    health_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    owner_team VARCHAR(128),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE service_dependencies (
    id UUID PRIMARY KEY,
    source_service_id UUID NOT NULL REFERENCES service_nodes(id) ON DELETE CASCADE,
    target_service_id UUID NOT NULL REFERENCES service_nodes(id) ON DELETE CASCADE,
    dependency_type VARCHAR(32) NOT NULL DEFAULT 'SYNC_HTTP',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (source_service_id, target_service_id, dependency_type)
);

CREATE TABLE anomaly_rules (
    id UUID PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    rule_type VARCHAR(32) NOT NULL,
    warning_threshold DOUBLE PRECISION NOT NULL,
    critical_threshold DOUBLE PRECISION NOT NULL,
    window_minutes INT NOT NULL DEFAULT 5,
    min_samples INT NOT NULL DEFAULT 5,
    enabled BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE correlation_groups (
    id UUID PRIMARY KEY,
    correlation_key VARCHAR(128) NOT NULL,
    candidate_root_service VARCHAR(128) NOT NULL,
    affected_services_json TEXT NOT NULL,
    correlation_score DOUBLE PRECISION NOT NULL,
    rationale TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    window_start TIMESTAMPTZ NOT NULL,
    window_end TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE anomalies (
    id UUID PRIMARY KEY,
    service_node_id UUID REFERENCES service_nodes(id) ON DELETE SET NULL,
    correlation_group_id UUID REFERENCES correlation_groups(id) ON DELETE SET NULL,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    anomaly_type VARCHAR(32) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    observed_value DOUBLE PRECISION NOT NULL,
    baseline_value DOUBLE PRECISION,
    severity VARCHAR(32) NOT NULL,
    lifecycle_status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    trace_id VARCHAR(128),
    correlation_id VARCHAR(128),
    context_json TEXT,
    detected_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    consumer_group VARCHAR(128) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_anomalies_svc_status_ts ON anomalies(service_name, lifecycle_status, detected_at DESC);
CREATE INDEX idx_anomalies_corr_group ON anomalies(correlation_group_id);

INSERT INTO anomaly_rules (id, service_name, metric_name, rule_type, warning_threshold, critical_threshold, window_minutes, min_samples, enabled) VALUES
    ('11111111-1111-1111-1111-111111111101', '*', 'db.pool.active_ratio', 'STATIC_THRESHOLD', 0.80, 0.90, 5, 1, TRUE),
    ('11111111-1111-1111-1111-111111111102', '*', 'jvm.memory.used_ratio', 'STATIC_THRESHOLD', 0.80, 0.90, 5, 1, TRUE),
    ('11111111-1111-1111-1111-111111111103', '*', 'kafka.consumer.lag', 'CONSUMER_LAG', 500.0, 2000.0, 5, 1, TRUE),
    ('11111111-1111-1111-1111-111111111104', '*', 'http.request.error_rate', 'ERROR_RATE', 0.05, 0.15, 5, 5, TRUE),
    ('11111111-1111-1111-1111-111111111105', '*', 'http.request.duration_ms', 'LATENCY_SPIKE', 500.0, 1500.0, 5, 5, TRUE);
