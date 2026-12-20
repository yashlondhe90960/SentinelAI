package com.sentinel.evaluation.service;

import com.sentinel.evaluation.dto.EvaluationDtos.DiagnosisCandidate;
import com.sentinel.evaluation.dto.EvaluationDtos.JudgeOutputDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmJudgeServiceTest {

    @Mock private ChatModel chatModel;

    @Test
    void shouldParseStructuredJudgeScores() {
        String judgeJson = """
                {
                  "relevance": 0.95,
                  "reasoning": 0.90,
                  "recommendationQuality": 0.88,
                  "clarity": 0.92,
                  "unsupportedAssertionsPenalty": 0.0,
                  "evaluationConfidence": 0.91,
                  "explanation": "Well-grounded diagnosis referencing exact HikariPool logs.",
                  "supportingObservations": ["Correctly cited db.pool.active_ratio=0.99"],
                  "identifiedIssues": []
                }
                """;
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(judgeJson)))));

        LlmJudgeService judge = new LlmJudgeService(chatModel, "gemini-2.5-flash");
        DiagnosisCandidate candidate = new DiagnosisCandidate(
                UUID.randomUUID(), "COMPLETED", "DB pool exhausted", "CRITICAL",
                List.of(), List.of("payment-service"), List.of("Check DB"), List.of(), List.of(),
                "gemini-2.5-flash", "v1.0.0", 100, 50, 500L
        );

        Optional<JudgeOutputDto> result = judge.evaluateQualitatively(candidate, "{\"db.pool.active_ratio\":0.99}", "DB pool exhaustion");
        assertThat(result).isPresent();
        assertThat(result.get().relevance()).isEqualTo(0.95);
        assertThat(result.get().identifiedIssues()).isEmpty();
    }

    @Test
    void shouldDegradeGracefullyWhenJudgeProviderFails() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("Provider timeout"));
        LlmJudgeService judge = new LlmJudgeService(chatModel, "gemini-2.5-flash");
        DiagnosisCandidate candidate = new DiagnosisCandidate(
                UUID.randomUUID(), "COMPLETED", "Summary", "HIGH",
                List.of(), List.of(), List.of(), List.of(), List.of(),
                "gemini-2.5-flash", "v1.0.0", 100, 50, 500L
        );

        assertThat(judge.evaluateQualitatively(candidate, "{}", null)).isEmpty();
    }
}
