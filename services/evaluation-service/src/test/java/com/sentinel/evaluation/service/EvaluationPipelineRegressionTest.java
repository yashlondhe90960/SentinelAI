package com.sentinel.evaluation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.evaluation.domain.EvaluationRun;
import com.sentinel.evaluation.dto.EvaluationDtos.RunComparisonDto;
import com.sentinel.evaluation.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvaluationPipelineRegressionTest {

    @Mock private EvaluationDatasetRepository datasetRepository;
    @Mock private EvaluationCaseRepository caseRepository;
    @Mock private EvaluationRunRepository runRepository;
    @Mock private EvaluationResultRepository resultRepository;
    @Mock private EvaluationFeedbackRepository feedbackRepository;
    @Mock private ModelPricingRepository pricingRepository;
    @Mock private DeterministicEvaluatorService deterministicEvaluator;
    @Mock private LlmJudgeService llmJudgeService;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private EvaluationPipelineService service;

    @BeforeEach
    void setUp() {
        service = new EvaluationPipelineService(
                datasetRepository, caseRepository, runRepository, resultRepository,
                feedbackRepository, pricingRepository, deterministicEvaluator, llmJudgeService,
                kafkaTemplate, new ObjectMapper(), "http://localhost:8083", false
        );
    }

    @Test
    void shouldFlagRegressionsBelowThresholds() {
        List<String> flags = service.detectRegressions(Map.of(
                "schemaValidityRate", 0.80,
                "avgGroundingScore", 0.65,
                "hallucinationRate", 0.25,
                "avgRootCauseAccuracy", 0.55
        ));
        assertThat(flags).hasSize(4);
    }

    @Test
    void shouldCompareTwoRunsAndComputeMetricDeltas() {
        UUID idA = UUID.randomUUID();
        UUID idB = UUID.randomUUID();
        EvaluationRun runA = new EvaluationRun(idA, UUID.randomUUID(), "OFFLINE", "gemini-2.0-flash", "v1.0.0", 0.2, false, 1, null, null);
        runA.complete("{\"avgRootCauseAccuracy\":0.75,\"avgGroundingScore\":0.80}", false, "[]");
        EvaluationRun runB = new EvaluationRun(idB, UUID.randomUUID(), "OFFLINE", "gemini-2.5-flash", "v1.1.0", 0.2, true, 1, null, null);
        runB.complete("{\"avgRootCauseAccuracy\":0.92,\"avgGroundingScore\":0.95}", false, "[]");

        when(runRepository.findById(idA)).thenReturn(Optional.of(runA));
        when(runRepository.findById(idB)).thenReturn(Optional.of(runB));

        RunComparisonDto cmp = service.compareRuns(idA, idB);
        assertThat(cmp.deltasBMinusA().get("avgRootCauseAccuracy")).isEqualTo(0.17);
        assertThat(cmp.deltasBMinusA().get("avgGroundingScore")).isEqualTo(0.15);
    }
}
