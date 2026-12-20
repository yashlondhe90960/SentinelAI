package com.sentinel.telemetry.service;

import com.sentinel.telemetry.repository.TelemetryEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class TelemetryRetentionService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryRetentionService.class);

    private final TelemetryEventRepository telemetryEventRepository;
    private final int retentionDays;

    public TelemetryRetentionService(
            TelemetryEventRepository telemetryEventRepository,
            @Value("${sentinel.telemetry.retention-days:7}") int retentionDays
    ) {
        this.telemetryEventRepository = telemetryEventRepository;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "0 15 * * * *")
    @Transactional
    public void purgeExpiredTelemetry() {
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        long deleted = telemetryEventRepository.deleteByEventTimestampBefore(cutoff);
        if (deleted > 0) {
            log.info("Purged {} expired telemetry events older than {} days", deleted, retentionDays);
        }
    }
}
