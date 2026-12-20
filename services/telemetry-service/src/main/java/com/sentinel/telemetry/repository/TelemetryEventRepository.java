package com.sentinel.telemetry.repository;

import com.sentinel.telemetry.domain.TelemetryEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.UUID;

public interface TelemetryEventRepository extends JpaRepository<TelemetryEvent, UUID> {
    boolean existsByEventId(UUID eventId);
    long deleteByEventTimestampBefore(Instant cutoff);
}
