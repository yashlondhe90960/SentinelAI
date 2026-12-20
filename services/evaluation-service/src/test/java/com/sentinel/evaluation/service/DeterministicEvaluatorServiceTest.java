package com.sentinel.evaluation.service;

import com.sentinel.evaluation.domain.ModelPricing;
import com.sentinel.evaluation.dto.EvaluationDtos.*;
import com.sentinel.evaluation.repository.ModelPricingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeterministicEvaluatorServiceTest {

    @Mock private ModelPricingRepository pricingRepository;
    private DeterministicEvaluatorService evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new DeterministicEvaluatorService(pricingRepository, 15_000, 8_000);
    }

    @Test
    void shouldScoreGroundedAccurateOfflineDiagnosisHigh() {
        when(pricingRepository.findByModelName("gemini-2.5-flash")).thenReturn(Optional.of(
                new ModelPricing(UUID.randomUUID(), "gemini-2.5-flash", new BigDecimal("0.1500"), new BigDecimal("0.6000"))
        ));

        DiagnosisCandidate candidate = new DiagnosisCandidate(
                UUID.randomUUID(), "COMPLETED",
                "Database connection pool exhaustion in payment-service caused timeouts.",
                "CRITICAL",
                List.of(new DiagnosisCandidate.HypothesisCandidate(
                        "HikariPool-1 connection pool exhausted", 0.92,
                        List.of("db.pool.active_ratio 0.99", "HikariPool-1 - Connection is not available")
                )),
                List.of("payment-service", "order-service"),
                List.of("Inspect active PostgreSQL queries"),
                List.of("pg_stat_activity"),
                List.of("No DB CPU telemetry"),
                "gemini-2.5-flash", "v1.0.0", 2000, 500, 1200L
        );

        String telemetry = "{\"metrics\":{\"db.pool.active_ratio\":0.99},\"logs\":[\"HikariPool-1 - Connection is not available\"]}";
        GroundTruthContext gt = new GroundTruthContext(
                "Database connection pool exhaustion in payment-service",
                List.of("hikari", "connection pool"),
                List.of("db.pool.active_ratio", "HikariPool-1"),
                List.of("payment-service", "order-service"),
                List.of("Inspect active PostgreSQL queries")
        );

        DeterministicScores scores = evaluator.evaluate(candidate, telemetry, Set.of("payment-service", "order-service"), gt);

        assertThat(scores.schemaValid()).isTrue();
        assertThat(scores.rootCauseAccuracy()).isEqualTo(1.0);
        assertThat(scores.evidenceGroundingScore()).isEqualTo(1.0);
        assertThat(scores.hallucinationCount()).isZero();
        assertThat(scores.affectedServicesF1()).isEqualTo(1.0);
        assertThat(scores.estimatedCostUsd()).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    void shouldDetectHallucinatedMetricAndNonexistentService() {
        DiagnosisCandidate candidate = new DiagnosisCandidate(
                UUID.randomUUID(), "COMPLETED", "CPU overload in billing-ghost-service", "HIGH",
                List.of(new DiagnosisCandidate.HypothesisCandidate(
                        "CPU spike", 0.80, List.of("cpu.usage=99.7% on billing-ghost-service")
                )),
                List.of("billing-ghost-service"),
                List.of("Restart service"), List.of(), List.of(),
                "gemini-2.5-flash", "v1.0.0", 500, 100, 900L
        );

        String telemetry = "{\"metrics\":{\"db.pool.active_ratio\":0.99}}";
        DeterministicScores scores = evaluator.evaluate(candidate, telemetry, Set.of("payment-service", "order-service"), null);

        assertThat(scores.hallucinationCount()).isGreaterThanOrEqualTo(2);
        assertThat(scores.evidenceGroundingScore()).isEqualTo(0.0);
        // Online mode (groundTruth == null) MUST NOT fabricate accuracy scores!
        assertThat(scores.rootCauseAccuracy()).isNull();
        assertThat(scores.affectedServicesF1()).isNull();
    }
}
