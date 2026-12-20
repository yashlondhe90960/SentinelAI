package com.sentinel.diagnosis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinel.contracts.EventEnvelope;
import com.sentinel.contracts.SentinelTopics;
import com.sentinel.contracts.events.AnomalyCorrelatedPayload;
import com.sentinel.contracts.events.DiagnosisCompletedPayload;
import com.sentinel.diagnosis.domain.*;
import com.sentinel.diagnosis.dto.DiagnosisDtos.*;
import com.sentinel.diagnosis.repository.*;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AiDiagnosisService {

    private static final Logger log = LoggerFactory.getLogger(AiDiagnosisService.class);
    private static final String PRODUCER = "ai-diagnosis-service";
    public static final String CONFIDENCE_DISCLAIMER =
            "Model confidence is an uncalibrated self-estimate, not a statistically calibrated probability.";

    private final ChatModel chatModel;
    private final DiagnosisTools diagnosisTools;
    private final PromptVersionRepository promptVersionRepository;
    private final ModelExecutionRepository modelExecutionRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final DiagnosisHypothesisRepository hypothesisRepository;
    private final DiagnosisRecommendationRepository recommendationRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final String defaultModelName;
    private final double defaultTemperature;

    public AiDiagnosisService(
            ChatModel chatModel,
            DiagnosisTools diagnosisTools,
            PromptVersionRepository promptVersionRepository,
            ModelExecutionRepository modelExecutionRepository,
            DiagnosisRepository diagnosisRepository,
            DiagnosisHypothesisRepository hypothesisRepository,
            DiagnosisRecommendationRepository recommendationRepository,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper,
            Validator validator,
            @Value("${spring.ai.google.genai.chat.options.model:gemini-2.5-flash}") String defaultModelName,
            @Value("${spring.ai.google.genai.chat.options.temperature:0.2}") double defaultTemperature
    ) {
        this.chatModel = chatModel;
        this.diagnosisTools = diagnosisTools;
        this.promptVersionRepository = promptVersionRepository;
        this.modelExecutionRepository = modelExecutionRepository;
        this.diagnosisRepository = diagnosisRepository;
        this.hypothesisRepository = hypothesisRepository;
        this.recommendationRepository = recommendationRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.defaultModelName = defaultModelName;
        this.defaultTemperature = defaultTemperature;
    }

    @Transactional
    public DiagnosisDetailResponse diagnoseCorrelatedAnomaly(AnomalyCorrelatedPayload payload, String correlationId) {
        Map<String, Object> context = Map.of(
                "correlationGroupId", payload.correlationGroupId().toString(),
                "primaryAnomalyId", payload.primaryAnomalyId().toString(),
                "candidateRootService", payload.candidateRootService(),
                "affectedServices", payload.affectedServices(),
                "correlationScore", payload.correlationScore(),
                "correlationRationale", payload.correlationRationale(),
                "windowStart", String.valueOf(payload.windowStart()),
                "windowEnd", String.valueOf(payload.windowEnd())
        );

        return executeDiagnosis(
                payload.primaryAnomalyId(),
                payload.correlationGroupId(),
                payload.candidateRootService(),
                payload.environment(),
                payload.correlationRationale(),
                payload.affectedServices(),
                context,
                null,
                null,
                null,
                true,
                true,
                correlationId
        );
    }

    @Transactional
    public DiagnosisDetailResponse diagnoseScenario(ScenarioDiagnosisRequest req) {
        return executeDiagnosis(
                null,
                null,
                req.primaryService(),
                req.environment() != null ? req.environment() : "eval",
                req.rationale() != null ? req.rationale() : "Offline evaluation scenario",
                req.affectedServices() != null ? req.affectedServices() : List.of(req.primaryService()),
                req.telemetryContext() != null ? req.telemetryContext() : Map.of(),
                req.modelName(),
                req.promptVersion(),
                req.temperature(),
                Boolean.TRUE.equals(req.toolsEnabled()),
                Boolean.TRUE.equals(req.publishEvent()),
                "eval-" + UUID.randomUUID()
        );
    }

    private DiagnosisDetailResponse executeDiagnosis(
            UUID anomalyId,
            UUID correlationGroupId,
            String primaryService,
            String environment,
            String rationale,
            List<String> affectedCandidateList,
            Map<String, Object> telemetryContext,
            String requestedModel,
            String requestedPromptVersion,
            Double requestedTemp,
            boolean toolsEnabled,
            boolean publishEvent,
            String correlationId
    ) {
        String modelName = (requestedModel != null && !requestedModel.isBlank()) ? requestedModel : defaultModelName;
        double temperature = requestedTemp != null ? requestedTemp : defaultTemperature;

        PromptVersion systemPrompt = promptVersionRepository
                .findFirstByRoleTypeAndActiveTrueOrderByCreatedAtDesc("SYSTEM")
                .orElse(null);
        PromptVersion userPrompt = (requestedPromptVersion != null && !requestedPromptVersion.isBlank())
                ? promptVersionRepository.findFirstByRoleTypeAndVersion("DIAGNOSIS", requestedPromptVersion)
                .orElseGet(() -> promptVersionRepository.findFirstByRoleTypeAndActiveTrueOrderByCreatedAtDesc("DIAGNOSIS").orElse(null))
                : promptVersionRepository.findFirstByRoleTypeAndActiveTrueOrderByCreatedAtDesc("DIAGNOSIS").orElse(null);

        String systemText = systemPrompt != null ? systemPrompt.getTemplateText()
                : "You are Sentinel AI. Never invent telemetry values. Return strictly valid JSON.";
        String userTemplate = userPrompt != null ? userPrompt.getTemplateText()
                : "Diagnose service {{primaryService}}.\nContext:\n{{contextJson}}\n\n{{formatInstructions}}";

        BeanOutputConverter<DiagnosisOutputDto> converter = new BeanOutputConverter<>(DiagnosisOutputDto.class);
        String renderedUserPrompt = userTemplate
                .replace("{{primaryService}}", primaryService)
                .replace("{{environment}}", environment != null ? environment : "prod")
                .replace("{{rationale}}", rationale != null ? rationale : "")
                .replace("{{affectedServices}}", String.join(", ", affectedCandidateList))
                .replace("{{contextJson}}", toJson(telemetryContext))
                .replace("{{formatInstructions}}", converter.getFormat());

        long startMs = System.currentTimeMillis();
        String rawResponse = null;
        Integer inputTokens = null;
        Integer outputTokens = null;
        DiagnosisOutputDto parsed = null;
        String executionStatus = "SUCCESS";
        String errorMessage = null;

        try {
            ChatResponse response = invokeGemini(systemText, renderedUserPrompt, modelName, temperature, toolsEnabled);
            rawResponse = extractContent(response);
            Usage usage = response != null && response.getMetadata() != null ? response.getMetadata().getUsage() : null;
            if (usage != null) {
                inputTokens = usage.getPromptTokens();
                outputTokens = usage.getCompletionTokens();
            }

            parsed = tryParseAndValidate(converter, rawResponse);
            if (parsed == null) {
                // One bounded schema-repair retry on malformed LLM output
                String repairPrompt = "Your previous output was invalid JSON or violated the required schema. "
                        + "Fix it without inventing any new telemetry facts.\nPrevious output:\n" + rawResponse
                        + "\n\nRequired format:\n" + converter.getFormat();
                ChatResponse retryResp = invokeGemini(systemText, repairPrompt, modelName, 0.0, false);
                rawResponse = extractContent(retryResp);
                parsed = tryParseAndValidate(converter, rawResponse);
                if (parsed == null) {
                    executionStatus = "FAILED_VALIDATION";
                    errorMessage = "Model response failed structured schema validation after repair retry";
                }
            }
        } catch (Exception ex) {
            log.error("Gemini diagnosis execution failed for service={}: {}", primaryService, ex.getMessage());
            executionStatus = "FAILED_PROVIDER";
            errorMessage = ex.getMessage();
        }

        long latencyMs = System.currentTimeMillis() - startMs;
        ModelExecution execution = new ModelExecution(
                UUID.randomUUID(),
                userPrompt != null ? userPrompt.getId() : null,
                modelName,
                temperature,
                inputTokens,
                outputTokens,
                latencyMs,
                toolsEnabled ? "[\"enabled\"]" : "[]",
                rawResponse,
                executionStatus,
                errorMessage
        );
        modelExecutionRepository.save(execution);

        String diagnosisStatus = "SUCCESS".equals(executionStatus) ? "COMPLETED" : executionStatus;
        UUID diagnosisId = UUID.randomUUID();
        Diagnosis diagnosis = new Diagnosis(
                diagnosisId,
                anomalyId,
                correlationGroupId,
                execution.getId(),
                primaryService,
                parsed != null ? parsed.summary() : "Diagnosis failed: " + errorMessage,
                parsed != null ? parsed.severity() : "MEDIUM",
                toJson(parsed != null ? parsed.affectedServices() : affectedCandidateList),
                toJson(parsed != null ? parsed.missingEvidence() : List.of()),
                toJson(parsed != null ? parsed.limitations() : List.of()),
                diagnosisStatus
        );
        diagnosisRepository.save(diagnosis);

        if (parsed != null) {
            int rank = 1;
            for (RootCauseHypothesisDto h : parsed.rootCauseHypotheses()) {
                hypothesisRepository.save(new DiagnosisHypothesis(
                        UUID.randomUUID(), diagnosisId, rank++, h.cause(), h.confidence(), toJson(h.evidence())
                ));
            }
            int prio = 1;
            for (String step : parsed.recommendedInvestigations()) {
                recommendationRepository.save(new DiagnosisRecommendation(UUID.randomUUID(), diagnosisId, prio++, step));
            }
        }

        String promptVerLabel = userPrompt != null ? userPrompt.getVersion() : "v1.0.0";
        if (publishEvent) {
            publishDiagnosisCompleted(diagnosis, execution, parsed, promptVerLabel, telemetryContext, correlationId);
        }

        return new DiagnosisDetailResponse(
                diagnosisId,
                anomalyId,
                correlationGroupId,
                primaryService,
                diagnosisStatus,
                diagnosis.getSummary(),
                diagnosis.getSeverity(),
                parsed != null ? parsed.rootCauseHypotheses() : List.of(),
                parsed != null ? parsed.affectedServices() : affectedCandidateList,
                parsed != null ? parsed.recommendedInvestigations() : List.of(),
                parsed != null ? parsed.missingEvidence() : List.of(),
                parsed != null ? parsed.limitations() : List.of(),
                modelName,
                promptVerLabel,
                temperature,
                inputTokens,
                outputTokens,
                latencyMs,
                CONFIDENCE_DISCLAIMER,
                diagnosis.getCreatedAt()
        );
    }

    private ChatResponse invokeGemini(String systemText, String userText, String modelName, double temperature, boolean toolsEnabled) {
        GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
                .model(modelName)
                .temperature(temperature)
                .build();

        ChatClient client = ChatClient.builder(chatModel).build();
        var spec = client.prompt()
                .system(systemText)
                .user(userText)
                .options(options);

        if (toolsEnabled) {
            spec = spec.tools(diagnosisTools);
        }
        return spec.call().chatResponse();
    }

    private DiagnosisOutputDto tryParseAndValidate(BeanOutputConverter<DiagnosisOutputDto> converter, String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            DiagnosisOutputDto dto = converter.convert(raw);
            if (dto == null) return null;
            Set<ConstraintViolation<DiagnosisOutputDto>> violations = validator.validate(dto);
            if (!violations.isEmpty()) {
                log.warn("Structured diagnosis validation failed: {}",
                        violations.stream().map(v -> v.getPropertyPath() + " " + v.getMessage()).collect(Collectors.joining("; ")));
                return null;
            }
            return dto;
        } catch (Exception ex) {
            log.warn("Structured diagnosis JSON parse failed: {}", ex.getMessage());
            return null;
        }
    }

    private String extractContent(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return null;
        }
        return response.getResult().getOutput().getText();
    }

    private void publishDiagnosisCompleted(
            Diagnosis diagnosis,
            ModelExecution execution,
            DiagnosisOutputDto parsed,
            String promptVersion,
            Map<String, Object> telemetryContext,
            String correlationId
    ) {
        List<DiagnosisCompletedPayload.HypothesisItem> hyps = parsed == null ? List.of() :
                parsed.rootCauseHypotheses().stream()
                        .map(h -> new DiagnosisCompletedPayload.HypothesisItem(h.cause(), h.confidence(), h.evidence()))
                        .toList();

        DiagnosisCompletedPayload eventPayload = new DiagnosisCompletedPayload(
                diagnosis.getId(),
                diagnosis.getAnomalyId(),
                diagnosis.getCorrelationGroupId(),
                diagnosis.getPrimaryService(),
                diagnosis.getStatus(),
                execution.getModelName(),
                promptVersion,
                execution.getTemperature(),
                execution.getLatencyMs(),
                execution.getInputTokens(),
                execution.getOutputTokens(),
                telemetryContext,
                diagnosis.getSummary(),
                hyps,
                parsed != null ? parsed.affectedServices() : List.of(),
                parsed != null ? parsed.recommendedInvestigations() : List.of(),
                parsed != null ? parsed.missingEvidence() : List.of(),
                parsed != null ? parsed.limitations() : List.of(),
                diagnosis.getSeverity()
        );
        EventEnvelope<DiagnosisCompletedPayload> envelope = EventEnvelope.of(
                SentinelTopics.DIAGNOSIS_COMPLETED, correlationId, PRODUCER, eventPayload
        );
        kafkaTemplate.send(SentinelTopics.DIAGNOSIS_COMPLETED, diagnosis.getId().toString(), envelope);
    }

    @Transactional(readOnly = true)
    public List<Diagnosis> listRecentDiagnoses() {
        return diagnosisRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public DiagnosisDetailResponse getDiagnosisDetail(UUID id) {
        Diagnosis d = diagnosisRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Diagnosis not found: " + id));
        ModelExecution exec = d.getModelExecutionId() != null
                ? modelExecutionRepository.findById(d.getModelExecutionId()).orElse(null)
                : null;
        String promptVer = (exec != null && exec.getPromptVersionId() != null)
                ? promptVersionRepository.findById(exec.getPromptVersionId()).map(PromptVersion::getVersion).orElse("unknown")
                : "unknown";

        List<RootCauseHypothesisDto> hypotheses = hypothesisRepository.findByDiagnosisIdOrderByRankOrderAsc(id).stream()
                .map(h -> new RootCauseHypothesisDto(h.getCause(), h.getConfidence(), fromJsonList(h.getEvidenceRefsJson())))
                .toList();
        List<String> recommendations = recommendationRepository.findByDiagnosisIdOrderByPriorityOrderAsc(id).stream()
                .map(DiagnosisRecommendation::getStepText)
                .toList();

        return new DiagnosisDetailResponse(
                d.getId(), d.getAnomalyId(), d.getCorrelationGroupId(), d.getPrimaryService(), d.getStatus(),
                d.getSummary(), d.getSeverity(), hypotheses,
                fromJsonList(d.getAffectedServicesJson()), recommendations,
                fromJsonList(d.getMissingEvidenceJson()), fromJsonList(d.getLimitationsJson()),
                exec != null ? exec.getModelName() : null, promptVer,
                exec != null ? exec.getTemperature() : null,
                exec != null ? exec.getInputTokens() : null,
                exec != null ? exec.getOutputTokens() : null,
                exec != null ? exec.getLatencyMs() : null,
                CONFIDENCE_DISCLAIMER, d.getCreatedAt()
        );
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
