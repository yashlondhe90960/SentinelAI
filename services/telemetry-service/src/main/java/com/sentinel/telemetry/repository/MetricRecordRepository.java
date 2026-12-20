package com.sentinel.telemetry.repository;

import com.sentinel.telemetry.domain.MetricRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.UUID;

public interface MetricRecordRepository extends JpaRepository<MetricRecord, UUID> {
    @Query("""
            SELECT m FROM MetricRecord m
            WHERE (:serviceName IS NULL OR m.serviceName = :serviceName)
              AND (:environment IS NULL OR m.environment = :environment)
              AND (:metricName IS NULL OR m.metricName = :metricName)
              AND m.eventTimestamp >= :fromTime
              AND m.eventTimestamp <= :toTime
            ORDER BY m.eventTimestamp DESC
            """)
    Page<MetricRecord> search(
            @Param("serviceName") String serviceName,
            @Param("environment") String environment,
            @Param("metricName") String metricName,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            Pageable pageable
    );
}
