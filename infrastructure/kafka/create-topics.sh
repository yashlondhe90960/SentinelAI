#!/usr/bin/env bash
set -euo pipefail

BOOTSTRAP_SERVER="${KAFKA_BOOTSTRAP_SERVERS:-localhost:9092}"
TOPICS=(
  "telemetry.ingested"
  "telemetry.ingested.dlt"
  "telemetry.processed"
  "telemetry.processed.dlt"
  "anomaly.detected"
  "anomaly.detected.dlt"
  "anomaly.correlated"
  "anomaly.correlated.dlt"
  "diagnosis.requested"
  "diagnosis.requested.dlt"
  "diagnosis.completed"
  "diagnosis.completed.dlt"
  "evaluation.requested"
  "evaluation.requested.dlt"
  "evaluation.completed"
  "evaluation.completed.dlt"
)

for topic in "${TOPICS[@]}"; do
  /opt/kafka/bin/kafka-topics.sh --bootstrap-server "$BOOTSTRAP_SERVER" \
    --create --if-not-exists --topic "$topic" --partitions 3 --replication-factor 1
done

echo "All Sentinel AI Kafka topics created."
