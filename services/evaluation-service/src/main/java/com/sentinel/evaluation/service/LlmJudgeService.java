package com.sentinel.evaluation.service;

import com.sentinel.evaluation.dto.EvaluationDtos.DiagnosisCandidate;
import com.sentinel.evaluation.dto.EvaluationDtos.JudgeOutputDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Track B — Versioned LLM-as-a-Judge using Spring AI + Google Gemini.
 * Evaluates qualitative dimensions (relevance, evidence-grounded reasoning, recommendation quality,
 * explanation clarity, unsupported assertions) while strictly forbidden from treating its own
 * ungrounded opinion as ground truth.
 */
@Service
public class LlmJudgeService {

    private static final Logger log = LoggerFactory.getLogger(LlmJudgeService.class);
    public static final String JUDGE_PROMPT_VERSION = "judge-v1.0.0";

    private static final String SYSTEM_PROMPT = """
            You are an impartial AI Diagnosis Quality Judge for Sentinel AI.
            Evaluate the candidate diagnosis strictly against the supplied telemetry evidence.
            RULES:
            1) Do NOT invent facts or treat your own unsupported assumptions as ground truth.
            2) Penalize any claim in the candidate diagnosis that is not supported by the supplied telemetry.
            3) Score each dimension on a 0.0 to 1.0 scale.
            4) Return strictly valid JSON matching the requested schema.
            """;

    private final ChatModel chatModel;
    private final String judgeModelName;

    public LlmJudgeService(
            ChatModel chatModel,
            @Value("${spring.ai.google.genai.chat.options.model:gemini-2.5-flash}") String judgeModelName
    ) {
        this.chatModel = chatModel;
        this.judgeModelName = judgeModelName;
    }

    public Optional<JudgeOutputDto> evaluateQualitatively(DiagnosisCandidate candidate, String suppliedTelemetryRaw, String expectedRootCause) {
        try {
            BeanOutputConverter<JudgeOutputDto> converter = new BeanOutputConverter<>(JudgeOutputDto.class);
            String userPrompt = "Supplied Telemetry:\n" + suppliedTelemetryRaw
                    + "\n\nKnown Ground Truth (if available): " + (expectedRootCause != null ? expectedRootCause : "N/A (Online evaluation)")
                    + "\n\nCandidate Diagnosis Summary: " + candidate.summary()
                    + "\nHypotheses: " + candidate.rootCauseHypotheses()
                    + "\nRecommendations: " + candidate.recommendedInvestigations()
                    + "\nMissing Evidence: " + candidate.missingEvidence()
                    + "\n\n" + converter.getFormat();

            GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
                    .model(judgeModelName)
                    .temperature(0.0)
                    .build();

            ChatResponse response = ChatClient.builder(chatModel).build()
                    .prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userPrompt)
                    .options(options)
                    .call()
                    .chatResponse();

            String text = response != null && response.getResult() != null && response.getResult().getOutput() != null
                    ? response.getResult().getOutput().getText() : null;
            if (text == null || text.isBlank()) {
                return Optional.empty();
            }
            return Optional.ofNullable(converter.convert(text));
        } catch (Exception ex) {
            log.warn("LLM-as-a-Judge skipped due to provider/parse error: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public String getJudgeModelName() {
        return judgeModelName;
    }
}
