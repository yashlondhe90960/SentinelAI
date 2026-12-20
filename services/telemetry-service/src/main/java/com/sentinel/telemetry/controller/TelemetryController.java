package com.sentinel.telemetry.controller;

import com.sentinel.telemetry.domain.*;
import com.sentinel.telemetry.dto.TelemetryDtos.*;
import com.sentinel.telemetry.repository.*;
import com.sentinel.telemetry.service.TelemetryIngestionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@RestController
@RequestMapping("/api/v1/telemetry")
public class TelemetryController {

    private final TelemetryIngestionService ingestionService;
    private final LogRecordRepository logRecordRepository;
    private final MetricRecordRepository metricRecordRepository;
    private final TraceRecordRepository traceRecordRepository;
    private final DeploymentEventRepository deploymentEventRepository;

    public TelemetryController(
            TelemetryIngestionService ingestionService,
            LogRecordRepository logRecordRepository,
            MetricRecordRepository metricRecordRepository,
            TraceRecordRepository traceRecordRepository,
            DeploymentEventRepository deploymentEventRepository
    ) {
        this.ingestionService = ingestionService;
        this.logRecordRepository = logRecordRepository;
        this.metricRecordRepository = metricRecordRepository;
        this.traceRecordRepository = traceRecordRepository;
        this.deploymentEventRepository = deploymentEventRepository;
    }

    @PostMapping("/logs")
    public ResponseEntity<IngestResponse> ingestLog(@Valid @RequestBody LogIngestRequest req) {
        IngestResponse res = ingestionService.ingestLog(req);
        return ResponseEntity.status(res.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED).body(res);
    }

    @PostMapping("/logs/batch")
    public ResponseEntity<BatchIngestResponse> ingestLogsBatch(@Valid @RequestBody BatchLogRequest req) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestionService.ingestLogsBatch(req.items()));
    }

    @PostMapping("/metrics")
    public ResponseEntity<IngestResponse> ingestMetric(@Valid @RequestBody MetricIngestRequest req) {
        IngestResponse res = ingestionService.ingestMetric(req);
        return ResponseEntity.status(res.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED).body(res);
    }

    @PostMapping("/metrics/batch")
    public ResponseEntity<BatchIngestResponse> ingestMetricsBatch(@Valid @RequestBody BatchMetricRequest req) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestionService.ingestMetricsBatch(req.items()));
    }

    @PostMapping("/traces")
    public ResponseEntity<IngestResponse> ingestTrace(@Valid @RequestBody TraceIngestRequest req) {
        IngestResponse res = ingestionService.ingestTrace(req);
        return ResponseEntity.status(res.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED).body(res);
    }

    @PostMapping("/traces/batch")
    public ResponseEntity<BatchIngestResponse> ingestTracesBatch(@Valid @RequestBody BatchTraceRequest req) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestionService.ingestTracesBatch(req.items()));
    }

    @PostMapping("/deployments")
    public ResponseEntity<DeploymentEvent> recordDeployment(@Valid @RequestBody DeploymentIngestRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ingestionService.recordDeployment(req));
    }

    @GetMapping("/logs")
    public Page<LogRecord> queryLogs(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) String logLevel,
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Instant toTime = to != null ? to : Instant.now();
        Instant fromTime = from != null ? from : toTime.minus(24, ChronoUnit.HOURS);
        return logRecordRepository.search(serviceName, environment, logLevel, traceId, fromTime, toTime, PageRequest.of(page, Math.min(size, 200)));
    }

    @GetMapping("/metrics")
    public Page<MetricRecord> queryMetrics(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) String metricName,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        Instant toTime = to != null ? to : Instant.now();
        Instant fromTime = from != null ? from : toTime.minus(24, ChronoUnit.HOURS);
        return metricRecordRepository.search(serviceName, environment, metricName, fromTime, toTime, PageRequest.of(page, Math.min(size, 500)));
    }

    @GetMapping("/traces")
    public Page<TraceRecord> queryTraces(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Instant toTime = to != null ? to : Instant.now();
        Instant fromTime = from != null ? from : toTime.minus(24, ChronoUnit.HOURS);
        return traceRecordRepository.search(serviceName, traceId, fromTime, toTime, PageRequest.of(page, Math.min(size, 200)));
    }

    @GetMapping("/deployments")
    public List<DeploymentEvent> queryDeployments(
            @RequestParam String serviceName,
            @RequestParam(defaultValue = "24") int windowHours
    ) {
        return deploymentEventRepository.findByServiceNameAndDeployedAtAfterOrderByDeployedAtDesc(
                serviceName, Instant.now().minus(Math.min(windowHours, 168), ChronoUnit.HOURS)
        );
    }
}
