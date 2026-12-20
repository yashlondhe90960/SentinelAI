CREATE TABLE telemetry_events (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    telemetry_type VARCHAR(16) NOT NULL,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    correlation_id VARCHAR(128),
    event_timestamp TIMESTAMPTZ NOT NULL,
    ingested_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE log_records (
    id UUID PRIMARY KEY,
    telemetry_event_id UUID NOT NULL REFERENCES telemetry_events(id) ON DELETE CASCADE,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    log_level VARCHAR(16) NOT NULL,
    message TEXT NOT NULL,
    trace_id VARCHAR(128),
    span_id VARCHAR(128),
    correlation_id VARCHAR(128),
    metadata_json TEXT,
    event_timestamp TIMESTAMPTZ NOT NULL
);

CREATE TABLE metric_records (
    id UUID PRIMARY KEY,
    telemetry_event_id UUID NOT NULL REFERENCES telemetry_events(id) ON DELETE CASCADE,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    metric_value DOUBLE PRECISION NOT NULL,
    unit VARCHAR(64),
    tags_json TEXT,
    event_timestamp TIMESTAMPTZ NOT NULL
);

CREATE TABLE metric_rollups_hourly (
    id BIGSERIAL PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    bucket_hour TIMESTAMPTZ NOT NULL,
    min_val DOUBLE PRECISION NOT NULL,
    max_val DOUBLE PRECISION NOT NULL,
    avg_val DOUBLE PRECISION NOT NULL,
    sample_count BIGINT NOT NULL,
    UNIQUE (service_name, environment, metric_name, bucket_hour)
);

CREATE TABLE trace_records (
    id UUID PRIMARY KEY,
    telemetry_event_id UUID NOT NULL REFERENCES telemetry_events(id) ON DELETE CASCADE,
    trace_id VARCHAR(128) NOT NULL,
    span_id VARCHAR(128) NOT NULL,
    parent_span_id VARCHAR(128),
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    operation_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    duration_ms BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    correlation_id VARCHAR(128)
);

CREATE TABLE deployment_events (
    id UUID PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL,
    version VARCHAR(128) NOT NULL,
    deployed_by VARCHAR(128),
    metadata_json TEXT,
    deployed_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_log_records_svc_env_ts ON log_records(service_name, environment, event_timestamp DESC);
CREATE INDEX idx_log_records_trace_id ON log_records(trace_id);
CREATE INDEX idx_metric_records_svc_name_ts ON metric_records(service_name, metric_name, event_timestamp DESC);
CREATE INDEX idx_trace_records_trace_id ON trace_records(trace_id);
CREATE INDEX idx_trace_records_svc_ts ON trace_records(service_name, start_time DESC);
CREATE INDEX idx_deployment_events_svc_ts ON deployment_events(service_name, deployed_at DESC);
