package com.sentinel.telemetry.repository;

import com.sentinel.telemetry.domain.TraceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.UUID;

public interface TraceRecordRepository extends JpaRepository<TraceRecord, UUID> {
    @Query("""
            SELECT t FROM TraceRecord t
            WHERE (:serviceName IS NULL OR t.serviceName = :serviceName)
              AND (:traceId IS NULL OR t.traceId = :traceId)
              AND t.startTime >= :fromTime
              AND t.startTime <= :toTime
            ORDER BY t.startTime DESC
            """)
    Page<TraceRecord> search(
            @Param("serviceName") String serviceName,
            @Param("traceId") String traceId,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            Pageable pageable
    );
}
