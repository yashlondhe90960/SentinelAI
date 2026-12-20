package com.sentinel.contracts;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        String eventVersion,
        Instant timestamp,
        String correlationId,
        String producer,
        T payload
) {
    public static final String CURRENT_VERSION = "1.0";

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(eventVersion, "eventVersion must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Objects.requireNonNull(producer, "producer must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }

    public static <T> EventEnvelope<T> of(
            String eventType,
            String correlationId,
            String producer,
            T payload
    ) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                eventType,
                CURRENT_VERSION,
                Instant.now(),
                correlationId != null ? correlationId : UUID.randomUUID().toString(),
                producer,
                payload
        );
    }
}
