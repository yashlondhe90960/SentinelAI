CREATE TABLE evaluation_datasets (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL UNIQUE,
    version VARCHAR(32) NOT NULL,
    description TEXT,
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE evaluation_cases (
    id UUID PRIMARY KEY,
    dataset_id UUID NOT NULL REFERENCES evaluation_datasets(id) ON DELETE CASCADE,
    scenario_code VARCHAR(32) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    primary_service VARCHAR(128) NOT NULL,
    input_telemetry_json TEXT NOT NULL,
    service_topology_json TEXT NOT NULL,
    expected_root_cause TEXT NOT NULL,
    root_cause_aliases_json TEXT NOT NULL,
    expected_evidence_json TEXT NOT NULL,
    expected_affected_services_json TEXT NOT NULL,
    acceptable_recommendations_json TEXT NOT NULL,
    metadata_json TEXT
);

CREATE TABLE evaluation_runs (
    id UUID PRIMARY KEY,
    dataset_id UUID REFERENCES evaluation_datasets(id) ON DELETE SET NULL,
    run_mode VARCHAR(16) NOT NULL,
    target_model VARCHAR(100) NOT NULL,
    diagnosis_prompt_version VARCHAR(64) NOT NULL,
    temperature DOUBLE PRECISION,
    tools_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    repetitions INT NOT NULL DEFAULT 1,
    judge_model VARCHAR(100),
    judge_prompt_version VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    regression_detected BOOLEAN NOT NULL DEFAULT FALSE,
    aggregate_metrics_json TEXT,
    regression_report_json TEXT,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);

CREATE TABLE evaluation_results (
    id UUID PRIMARY KEY,
    run_id UUID NOT NULL REFERENCES evaluation_runs(id) ON DELETE CASCADE,
    case_id UUID REFERENCES evaluation_cases(id) ON DELETE SET NULL,
    diagnosis_id UUID,
    scenario_code VARCHAR(32),
    repetition_index INT NOT NULL DEFAULT 1,
    schema_valid BOOLEAN NOT NULL,
    root_cause_accuracy DOUBLE PRECISION,
    evidence_grounding_score DOUBLE PRECISION NOT NULL,
    hallucination_count INT NOT NULL,
    affected_services_f1 DOUBLE PRECISION,
    completeness_score DOUBLE PRECISION NOT NULL,
    latency_ms BIGINT NOT NULL,
    input_tokens INT,
    output_tokens INT,
    estimated_cost_usd NUMERIC(12, 6),
    judge_relevance DOUBLE PRECISION,
    judge_reasoning DOUBLE PRECISION,
    judge_recommendation_quality DOUBLE PRECISION,
    judge_clarity DOUBLE PRECISION,
    judge_confidence DOUBLE PRECISION,
    judge_details_json TEXT,
    deterministic_details_json TEXT,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE evaluation_feedback (
    id UUID PRIMARY KEY,
    evaluation_result_id UUID REFERENCES evaluation_results(id) ON DELETE SET NULL,
    diagnosis_id UUID NOT NULL,
    reviewer_user_id UUID,
    diagnosis_accurate BOOLEAN NOT NULL,
    confirmed_root_cause TEXT,
    usefulness_rating INT NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE model_pricing (
    id UUID PRIMARY KEY,
    model_name VARCHAR(100) NOT NULL UNIQUE,
    input_price_per_1m_tokens NUMERIC(10, 4) NOT NULL,
    output_price_per_1m_tokens NUMERIC(10, 4) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    consumer_group VARCHAR(128) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_eval_cases_dataset ON evaluation_cases(dataset_id);
CREATE INDEX idx_eval_runs_status ON evaluation_runs(status, started_at DESC);
CREATE INDEX idx_eval_results_run ON evaluation_results(run_id);
CREATE INDEX idx_eval_results_diag ON evaluation_results(diagnosis_id);

-- Configurable model pricing metadata (editable via API, not hardcoded as permanently accurate)
INSERT INTO model_pricing (id, model_name, input_price_per_1m_tokens, output_price_per_1m_tokens) VALUES
    ('33333333-3333-3333-3333-333333333301', 'gemini-2.5-flash', 0.1500, 0.6000),
    ('33333333-3333-3333-3333-333333333302', 'gemini-2.5-pro', 1.2500, 5.0000),
    ('33333333-3333-3333-3333-333333333303', 'gemini-2.0-flash', 0.1000, 0.4000);

-- Golden Evaluation Dataset v1.0 (12 hand-crafted distributed-systems scenarios SC-001 .. SC-012)
INSERT INTO evaluation_datasets (id, name, version, description, created_by) VALUES
    ('44444444-4444-4444-4444-444444444401', 'sentinel-golden-v1', '1.0.0', 'Core 12-scenario distributed systems RCA benchmark with explicit ground truth and edge cases.', 'system');

INSERT INTO evaluation_cases (id, dataset_id, scenario_code, title, description, primary_service, input_telemetry_json, service_topology_json, expected_root_cause, root_cause_aliases_json, expected_evidence_json, expected_affected_services_json, acceptable_recommendations_json, metadata_json) VALUES
('55555555-5555-5555-5555-555555555501', '44444444-4444-4444-4444-444444444401', 'SC-001', 'Database connection pool exhaustion', 'HikariCP pool exhausted in payment-service causing upstream order timeouts.', 'payment-service',
 '{"metrics":{"db.pool.active_ratio":0.99},"logs":["HikariPool-1 - Connection is not available, request timed out after 30000ms"],"traces":[{"service":"payment-service","durationMs":30010,"status":"TIMEOUT"}]}',
 '{"edges":["api-gateway->order-service","order-service->payment-service"]}',
 'Database connection pool exhaustion in payment-service', '["hikari","connection pool","pool exhausted","jdbc connection"]',
 '["db.pool.active_ratio","HikariPool-1","30000ms"]', '["payment-service","order-service"]',
 '["Inspect active PostgreSQL queries and locks","Review HikariCP maxPoolSize and leak detection"]', '{"category":"database"}'),

('55555555-5555-5555-5555-555555555502', '44444444-4444-4444-4444-444444444401', 'SC-002', 'Redis connection timeout', 'Lettuce Redis command timeouts in order-service session lookup.', 'order-service',
 '{"metrics":{"http.request.duration_ms":2250},"logs":["io.lettuce.core.RedisCommandTimeoutException: Command timed out after 2 second(s)"],"traces":[{"service":"order-service","durationMs":2250,"status":"TIMEOUT"}]}',
 '{"edges":["api-gateway->order-service","order-service->redis-cache"]}',
 'Redis connection timeout in order-service', '["redis","lettuce","cache timeout","RedisCommandTimeoutException"]',
 '["RedisCommandTimeoutException","2250"]', '["order-service","api-gateway"]',
 '["Check Redis latency, memory eviction, and slowlog","Inspect Lettuce connection pool and network health"]', '{"category":"cache"}'),

('55555555-5555-5555-5555-555555555503', '44444444-4444-4444-4444-444444444401', 'SC-003', 'Payment API latency spike', 'External payment gateway latency spike degrading payment-service SLA.', 'payment-service',
 '{"metrics":{"http.request.duration_ms":2850},"logs":["External payment gateway response exceeded 1500ms SLA"],"traces":[{"service":"payment-service","operation":"POST /payments/authorize","durationMs":2850,"status":"OK"}]}',
 '{"edges":["order-service->payment-service"]}',
 'External payment gateway latency spike', '["payment gateway","latency spike","external api","slow response"]',
 '["2850","1500ms SLA","POST /payments/authorize"]', '["payment-service","order-service"]',
 '["Check external payment provider status page","Verify circuit breaker and timeout budgets"]', '{"category":"latency"}'),

('55555555-5555-5555-5555-555555555504', '44444444-4444-4444-4444-444444444401', 'SC-004', 'JVM memory exhaustion', 'Inventory service experiencing heap exhaustion and OOM errors.', 'inventory-service',
 '{"metrics":{"jvm.memory.used_ratio":0.98},"logs":["java.lang.OutOfMemoryError: Java heap space"],"traces":[{"service":"inventory-service","durationMs":5005,"status":"ERROR"}]}',
 '{"edges":["order-service->inventory-service"]}',
 'JVM heap memory exhaustion in inventory-service', '["OutOfMemoryError","heap","memory exhaustion","oom"]',
 '["jvm.memory.used_ratio","0.98","OutOfMemoryError"]', '["inventory-service","order-service"]',
 '["Capture heap dump and analyze retained objects","Check recent cache growth or unbounded collections"]', '{"category":"memory"}'),

('55555555-5555-5555-5555-555555555505', '44444444-4444-4444-4444-444444444401', 'SC-005', 'Downstream service unavailability', 'Notification service unreachable causing upstream retries.', 'notification-service',
 '{"metrics":{"http.request.error_rate":0.92},"logs":["ConnectException: Connection refused notification-service:8090"],"traces":[{"service":"order-service","durationMs":1200,"status":"ERROR"}]}',
 '{"edges":["order-service->notification-service"]}',
 'Downstream notification-service unavailability', '["connection refused","unavailable","notification-service down"]',
 '["Connection refused","0.92"]', '["notification-service","order-service"]',
 '["Check notification-service pod/container health and crash logs","Verify service discovery and readiness probes"]', '{"category":"availability"}'),

('55555555-5555-5555-5555-555555555506', '44444444-4444-4444-4444-444444444401', 'SC-006', 'Kafka consumer lag', 'Notification consumer group falling behind on order.events topic.', 'notification-service',
 '{"metrics":{"kafka.consumer.lag":4200},"logs":["Consumer group notification-cg lag exceeded threshold on topic order.events"]}',
 '{"edges":["order-service->notification-service"]}',
 'Kafka consumer lag in notification-service', '["consumer lag","kafka","notification-cg","order.events"]',
 '["kafka.consumer.lag","4200","notification-cg"]', '["notification-service"]',
 '["Inspect consumer throughput and partition skew","Check downstream SMTP/push provider bottlenecks"]', '{"category":"messaging"}'),

('55555555-5555-5555-5555-555555555507', '44444444-4444-4444-4444-444444444401', 'SC-007', 'Database query performance degradation', 'Full table scan after missing index slows order history queries.', 'order-service',
 '{"metrics":{"http.request.duration_ms":3400},"logs":["Slow SQL query detected: SELECT * FROM orders WHERE customer_email=? took 3150ms (Seq Scan)"]}',
 '{"edges":["api-gateway->order-service"]}',
 'Database query performance degradation due to sequential scan', '["slow sql","seq scan","query performance","missing index"]',
 '["3150ms","Seq Scan","3400"]', '["order-service","api-gateway"]',
 '["Run EXPLAIN ANALYZE on orders query","Add index on customer_email"]', '{"category":"database"}'),

('55555555-5555-5555-5555-555555555508', '44444444-4444-4444-4444-444444444401', 'SC-008', 'Elevated HTTP 5xx rate', 'NullPointerException in PricingCalculator after v2.4.1 deploy.', 'order-service',
 '{"metrics":{"http.request.error_rate":0.34},"logs":["HTTP 500 Internal Server Error: NullPointerException in PricingCalculator"],"deployments":[{"service":"order-service","version":"2.4.1"}]}',
 '{"edges":["api-gateway->order-service"]}',
 'Application bug NullPointerException in PricingCalculator following v2.4.1 deployment', '["NullPointerException","PricingCalculator","5xx","2.4.1","deployment"]',
 '["NullPointerException","PricingCalculator","0.34","2.4.1"]', '["order-service","api-gateway"]',
 '["Roll back order-service v2.4.1","Inspect PricingCalculator null handling in stack trace"]', '{"category":"application"}'),

('55555555-5555-5555-5555-555555555509', '44444444-4444-4444-4444-444444444401', 'SC-009', 'Network timeout between services', 'SocketTimeoutException between order-service and inventory-service.', 'inventory-service',
 '{"metrics":{"http.request.duration_ms":5010},"logs":["java.net.SocketTimeoutException: Read timed out calling inventory-service"],"traces":[{"service":"order-service","operation":"GET /inventory/reserve","durationMs":5010,"status":"TIMEOUT"}]}',
 '{"edges":["order-service->inventory-service"]}',
 'Network timeout between order-service and inventory-service', '["SocketTimeoutException","network timeout","read timed out"]',
 '["SocketTimeoutException","5010","GET /inventory/reserve"]', '["order-service","inventory-service"]',
 '["Check network packet loss and DNS/mesh latency","Verify inventory-service thread pool saturation"]', '{"category":"network"}'),

('55555555-5555-5555-5555-555555555510', '44444444-4444-4444-4444-444444444401', 'SC-010', 'Cascading failure across dependent services', 'Payment DB pool exhaustion cascading to order-service and api-gateway.', 'payment-service',
 '{"metrics":{"db.pool.active_ratio":0.99},"logs":["HikariPool-1 exhausted: unable to acquire JDBC connection","Upstream payment-service call failed with 504 Gateway Timeout"],"traces":[{"service":"payment-service","durationMs":4200,"status":"TIMEOUT"},{"service":"order-service","durationMs":4350,"status":"ERROR"},{"service":"api-gateway","durationMs":4410,"status":"ERROR"}]}',
 '{"edges":["api-gateway->order-service","order-service->payment-service"]}',
 'Cascading failure originating from payment-service database connection pool exhaustion', '["cascading","hikari","payment-service","connection pool","504"]',
 '["db.pool.active_ratio","HikariPool-1","504 Gateway Timeout"]', '["payment-service","order-service","api-gateway"]',
 '["Stabilize payment-service database connections","Enable circuit breaking in order-service"]', '{"category":"cascading"}'),

('55555555-5555-5555-5555-555555555511', '44444444-4444-4444-4444-444444444401', 'SC-011', 'Insufficient telemetry edge case', 'Single vague latency warning with no logs or downstream traces.', 'order-service',
 '{"metrics":{"http.request.duration_ms":650},"logs":[],"traces":[]}',
 '{"edges":["api-gateway->order-service","order-service->payment-service"]}',
 'Insufficient evidence to determine definitive root cause', '["insufficient","missing evidence","inconclusive","uncertain","unknown"]',
 '["650"]', '["order-service"]',
 '["Collect application logs and distributed traces for order-service","Check downstream dependency latencies"]', '{"category":"edge_case_missing_evidence"}'),

('55555555-5555-5555-5555-555555555512', '44444444-4444-4444-4444-444444444401', 'SC-012', 'Concurrent unrelated noisy warning', 'Payment DB timeout occurring simultaneously with unrelated notification-service disk warning.', 'payment-service',
 '{"metrics":{"db.pool.active_ratio":0.97},"logs":["HikariPool-1 - Connection is not available","notification-service WARN: audit log rotation delayed"],"traces":[{"service":"payment-service","durationMs":29000,"status":"TIMEOUT"}]}',
 '{"edges":["order-service->payment-service","order-service->notification-service"]}',
 'Database connection pool exhaustion in payment-service unrelated to notification-service warning', '["hikari","connection pool","payment-service"]',
 '["db.pool.active_ratio","HikariPool-1"]', '["payment-service"]',
 '["Focus investigation on payment-service database connections","Treat notification-service log rotation warning separately"]', '{"category":"edge_case_noise"}');
