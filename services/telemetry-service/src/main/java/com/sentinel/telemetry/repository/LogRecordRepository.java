package com.sentinel.telemetry.repository;

import com.sentinel.telemetry.domain.LogRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.UUID;

public interface LogRecordRepository extends JpaRepository<LogRecord, UUID> {
    @Query("""
            SELECT l FROM LogRecord l
            WHERE (:serviceName IS NULL OR l.serviceName = :serviceName)
              AND (:environment IS NULL OR l.environment = :environment)
              AND (:logLevel IS NULL OR l.logLevel = :logLevel)
              AND (:traceId IS NULL OR l.traceId = :traceId)
              AND l.eventTimestamp >= :fromTime
              AND l.eventTimestamp <= :toTime
            ORDER BY l.eventTimestamp DESC
            """)
    Page<LogRecord> search(
            @Param("serviceName") String serviceName,
            @Param("environment") String environment,
            @Param("logLevel") String logLevel,
            @Param("traceId") String traceId,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            Pageable pageable
    );
}
