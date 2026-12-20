package com.sentinel.contracts;

public final class SentinelTopics {

    private SentinelTopics() {}

    public static final String TELEMETRY_INGESTED = "telemetry.ingested";
    public static final String TELEMETRY_PROCESSED = "telemetry.processed";
    public static final String ANOMALY_DETECTED = "anomaly.detected";
    public static final String ANOMALY_CORRELATED = "anomaly.correlated";
    public static final String DIAGNOSIS_REQUESTED = "diagnosis.requested";
    public static final String DIAGNOSIS_COMPLETED = "diagnosis.completed";
    public static final String EVALUATION_REQUESTED = "evaluation.requested";
    public static final String EVALUATION_COMPLETED = "evaluation.completed";

    public static final String DLT_SUFFIX = ".dlt";
    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    public static String dltOf(String topic) {
        return topic + DLT_SUFFIX;
    }
}
