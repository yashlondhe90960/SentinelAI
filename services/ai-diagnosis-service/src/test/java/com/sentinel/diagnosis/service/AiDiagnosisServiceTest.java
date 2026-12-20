package com.sentinel.diagnosis.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.diagnosis.dto.DiagnosisDtos.DiagnosisDetailResponse;
import com.sentinel.diagnosis.dto.DiagnosisDtos.ScenarioDiagnosisRequest;
import com.sentinel.diagnosis.repository.*;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiDiagnosisServiceTest {

    private static final String VALID_JSON = """
            {
              "summary": "Database connection pool exhaustion in payment-service caused cascading timeouts in order-service.",
              "rootCauseHypotheses": [
                {
                  "cause": "HikariPool-1 exhausted in payment-service",
                  "confidence": 0.91,
                  "evidence": ["db.pool.active_ratio=0.98", "HikariPool-1 - Connection is not available"]
                }
              ],
              "affectedServices": ["payment-service", "order-service"],
              "recommendedInvestigations": ["Inspect active PostgreSQL queries and lock waits", "Check HikariCP maxPoolSize and connection leak logs"],
              "missingEvidence": ["pg_stat_activity snapshot"],
              "limitations": ["No database CPU metrics included in context"],
              "severity": "CRITICAL"
            }
            """;

    @Mock private ChatModel chatModel;
    @Mock private DiagnosisTools diagnosisTools;
    @Mock private PromptVersionRepository promptVersionRepository;
    @Mock private ModelExecutionRepository modelExecutionRepository;
    @Mock private DiagnosisRepository diagnosisRepository;
    @Mock private DiagnosisHypothesisRepository hypothesisRepository;
    @Mock private DiagnosisRecommendationRepository recommendationRepository;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private AiDiagnosisService service;

    @BeforeEach
    void setUp() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        service = new AiDiagnosisService(
                chatModel, diagnosisTools, promptVersionRepository, modelExecutionRepository,
                diagnosisRepository, hypothesisRepository, recommendationRepository, kafkaTemplate,
                new ObjectMapper(), validator, "gemini-2.5-flash", 0.2
        );
        lenient().when(promptVersionRepository.findFirstByRoleTypeAndActiveTrueOrderByCreatedAtDesc(any()))
                .thenReturn(Optional.empty());
    }

    @Test
    void shouldGenerateStructuredDiagnosisAndPublishEvent() {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponseOf(VALID_JSON));

        DiagnosisDetailResponse res = service.diagnoseScenario(new ScenarioDiagnosisRequest(
                "payment-service", "prod", "DB pool spike", List.of("payment-service", "order-service"),
                Map.of("db.pool.active_ratio", 0.98), null, null, null, false, true
        ));

        assertThat(res.status()).isEqualTo("COMPLETED");
        assertThat(res.severity()).isEqualTo("CRITICAL");
        assertThat(res.rootCauseHypotheses()).hasSize(1);
        assertThat(res.confidenceDisclaimer()).contains("uncalibrated");
        verify(diagnosisRepository).save(any());
        verify(hypothesisRepository).save(any());
        verify(recommendationRepository, times(2)).save(any());
        verify(kafkaTemplate).send(eq(SentinelTopics.DIAGNOSIS_COMPLETED), any(), any());
    }

    @Test
    void shouldRecoverFromMalformedJsonViaRepairRetry() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(chatResponseOf("NOT VALID JSON AT ALL"))
                .thenReturn(chatResponseOf(VALID_JSON));

        DiagnosisDetailResponse res = service.diagnoseScenario(new ScenarioDiagnosisRequest(
                "payment-service", "prod", "DB pool spike", List.of("payment-service"),
                Map.of(), null, null, null, false, false
        ));

        assertThat(res.status()).isEqualTo("COMPLETED");
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void shouldRecordFailedValidationWhenRepairAlsoFails() {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponseOf("{invalid"));

        DiagnosisDetailResponse res = service.diagnoseScenario(new ScenarioDiagnosisRequest(
                "payment-service", "prod", "DB pool spike", List.of("payment-service"),
                Map.of(), null, null, null, false, false
        ));

        assertThat(res.status()).isEqualTo("FAILED_VALIDATION");
        verify(modelExecutionRepository).save(any());
        verify(diagnosisRepository).save(any());
    }

    @Test
    void shouldRecordFailedProviderWhenGeminiThrows() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("503 Gemini unavailable"));

        DiagnosisDetailResponse res = service.diagnoseScenario(new ScenarioDiagnosisRequest(
                "payment-service", "prod", "DB pool spike", List.of("payment-service"),
                Map.of(), null, null, null, false, false
        ));

        assertThat(res.status()).isEqualTo("FAILED_PROVIDER");
        verify(modelExecutionRepository).save(any());
    }

    private ChatResponse chatResponseOf(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
