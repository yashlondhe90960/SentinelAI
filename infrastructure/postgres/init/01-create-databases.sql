-- Creates 5 isolated databases for strict database-per-service ownership.
-- Executed automatically by PostgreSQL container on initial volume creation.

CREATE DATABASE sentinel_auth;
CREATE DATABASE sentinel_telemetry;
CREATE DATABASE sentinel_observability;
CREATE DATABASE sentinel_diagnosis;
CREATE DATABASE sentinel_evaluation;
