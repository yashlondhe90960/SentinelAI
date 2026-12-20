package com.sentinel.evaluation.service;

import com.sentinel.evaluation.domain.ModelPricing;
import com.sentinel.evaluation.dto.EvaluationDtos.*;
import com.sentinel.evaluation.repository.ModelPricingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Track A — Pure-Java Deterministic Evaluators (zero LLM involvement).
 * Evaluates schema validity, evidence grounding, hallucination detection,
 * ground-truth root cause accuracy (ONLY when ground truth exists),
 * affected-service F1, completeness, latency/token limits, and configurable cost.
 */
@Service
public class DeterministicEvaluatorService {

    private static final Set<String> VALID_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");
    private static final BigDecimal ONE_MILLION = BigDecimal.valueOf(1_000_000L);

    private final ModelPricingRepository pricingRepository;
    private final long maxLatencyMs;
    private final int maxTotalTokens;

    public DeterministicEvaluatorService(
            ModelPricingRepository pricingRepository,
            @Value("${sentinel.eval.limits.max-latency-ms:15000}") long maxLatencyMs,
            @Value("${sentinel.eval.limits.max-total-tokens:8000}") int maxTotalTokens
    ) {
        this.pricingRepository = pricingRepository;
        this.maxLatencyMs = maxLatencyMs;
        this.maxTotalTokens = maxTotalTokens;
    }

    public DeterministicScores evaluate(
            DiagnosisCandidate candidate,
            String suppliedTelemetryRaw,
            Set<String> knownTopologyServices,
            GroundTruthContext groundTruth
    ) {
        List<String> issues = new ArrayList<>();
        String telemetryLower = suppliedTelemetryRaw == null ? "" : suppliedTelemetryRaw.toLowerCase(Locale.ROOT);

        // 1. Schema & Required Fields Validity
        boolean schemaValid = checkSchemaValidity(candidate, issues);

        // 2. Evidence Grounding & Hallucination Detection
        List<String> citedEvidence = candidate.rootCauseHypotheses() == null ? List.of() :
                candidate.rootCauseHypotheses().stream()
                        .filter(h -> h.evidence() != null)
                        .flatMap(h -> h.evidence().stream())
                        .toList();

        int supportedClaims = 0;
        int hallucinations = 0;

        for (String claim : citedEvidence) {
            if (isEvidenceGrounded(claim, telemetryLower)) {
                supportedClaims++;
            } else {
                hallucinations++;
                issues.add("Unsupported/ungrounded evidence claim: " + claim);
            }
        }

        // Check for fabricated service names not in topology/telemetry
        if (knownTopologyServices != null && !knownTopologyServices.isEmpty() && candidate.affectedServices() != null) {
            for (String svc : candidate.affectedServices()) {
                if (!knownTopologyServices.contains(svc) && !telemetryLower.contains(svc.toLowerCase(Locale.ROOT))) {
                    hallucinations++;
                    issues.add("Nonexistent service referenced: " + svc);
                }
            }
        }

        double groundingScore = citedEvidence.isEmpty()
                ? (schemaValid ? 0.5 : 0.0)
                : (double) supportedClaims / citedEvidence.size();

        // 3. Ground-Truth Root Cause Accuracy (NEVER fabricated when groundTruth is null)
        Double rootCauseAccuracy = null;
        Double affectedServicesF1 = null;
        double completenessScore;

        if (groundTruth != null) {
            rootCauseAccuracy = computeRootCauseMatch(candidate, groundTruth);
            if (rootCauseAccuracy < 1.0) {
                issues.add("Predicted root cause did not match ground truth: " + groundTruth.expectedRootCause());
            }
            affectedServicesF1 = computeF1(candidate.affectedServices(), groundTruth.expectedAffectedServices());
            completenessScore = computeGroundTruthCompleteness(candidate, groundTruth);
        } else {
            completenessScore = computeOnlineCompleteness(candidate);
        }

        // 4. Latency, Tokens & Configurable Cost
        long latency = candidate.latencyMs() != null ? candidate.latencyMs() : 0L;
        int inTok = candidate.inputTokens() != null ? candidate.inputTokens() : 0;
        int outTok = candidate.outputTokens() != null ? candidate.outputTokens() : 0;
        boolean latencyOk = latency <= maxLatencyMs;
        boolean tokensOk = (inTok + outTok) <= maxTotalTokens;
        if (!latencyOk) issues.add("Latency exceeded limit: " + latency + "ms > " + maxLatencyMs + "ms");
        if (!tokensOk) issues.add("Token usage exceeded limit: " + (inTok + outTok) + " > " + maxTotalTokens);

        BigDecimal estimatedCost = estimateCost(candidate.modelName(), inTok, outTok);

        return new DeterministicScores(
                schemaValid,
                rootCauseAccuracy,
                round4(groundingScore),
                hallucinations,
                affectedServicesF1 != null ? round4(affectedServicesF1) : null,
                round4(completenessScore),
                latencyOk,
                tokensOk,
                estimatedCost,
                issues
        );
    }

    private boolean checkSchemaValidity(DiagnosisCandidate c, List<String> issues) {
        boolean valid = true;
        if (c == null || !"COMPLETED".equalsIgnoreCase(c.status())) {
            issues.add("Diagnosis status is not COMPLETED");
            return false;
        }
        if (c.summary() == null || c.summary().isBlank()) {
            issues.add("Missing required field: summary");
            valid = false;
        }
        if (c.rootCauseHypotheses() == null || c.rootCauseHypotheses().isEmpty()) {
            issues.add("Missing required field: rootCauseHypotheses");
            valid = false;
        } else {
            for (var h : c.rootCauseHypotheses()) {
                if (h.cause() == null || h.cause().isBlank()) {
                    issues.add("Hypothesis missing cause");
                    valid = false;
                }
                if (h.confidence() < 0.0 || h.confidence() > 1.0) {
                    issues.add("Hypothesis confidence out of [0,1]: " + h.confidence());
                    valid = false;
                }
            }
        }
        if (c.recommendedInvestigations() == null || c.recommendedInvestigations().isEmpty()) {
            issues.add("Missing required field: recommendedInvestigations");
            valid = false;
        }
        if (c.severity() == null || !VALID_SEVERITIES.contains(c.severity().toUpperCase(Locale.ROOT))) {
            issues.add("Invalid severity: " + c.severity());
            valid = false;
        }
        return valid;
    }

    private boolean isEvidenceGrounded(String claim, String telemetryLower) {
        if (claim == null || claim.isBlank() || telemetryLower.isBlank()) return false;
        String claimLower = claim.toLowerCase(Locale.ROOT);
        if (telemetryLower.contains(claimLower)) {
            return true;
        }
        // Check numeric values cited in claim appear in supplied telemetry
        Matcher m = NUMBER_TOKEN.matcher(claimLower);
        boolean hadNumbers = false;
        boolean allNumbersPresent = true;
        while (m.find()) {
            hadNumbers = true;
            if (!telemetryLower.contains(m.group())) {
                allNumbersPresent = false;
                break;
            }
        }
        if (hadNumbers && !allNumbersPresent) {
            return false;
        }
        // Token overlap check for significant keywords (>= 4 chars)
        String[] tokens = claimLower.split("[^a-z0-9._-]+");
        int significant = 0, matched = 0;
        for (String t : tokens) {
            if (t.length() >= 4) {
                significant++;
                if (telemetryLower.contains(t)) matched++;
            }
        }
        return significant > 0 && ((double) matched / significant) >= 0.4;
    }

    private double computeRootCauseMatch(DiagnosisCandidate c, GroundTruthContext gt) {
        String combinedText = ((c.summary() != null ? c.summary() : "") + " " +
                (c.rootCauseHypotheses() == null ? "" : c.rootCauseHypotheses().stream()
                        .map(DiagnosisCandidate.HypothesisCandidate::cause).reduce("", (a, b) -> a + " " + b)))
                .toLowerCase(Locale.ROOT);

        if (gt.expectedRootCause() != null && combinedText.contains(gt.expectedRootCause().toLowerCase(Locale.ROOT))) {
            return 1.0;
        }
        if (gt.rootCauseAliases() != null && !gt.rootCauseAliases().isEmpty()) {
            long matches = gt.rootCauseAliases().stream()
                    .filter(alias -> combinedText.contains(alias.toLowerCase(Locale.ROOT)))
                    .count();
            if (matches >= 2) return 1.0;
            if (matches == 1) return 0.7;
        }
        return 0.0;
    }

    private double computeF1(List<String> predicted, List<String> expected) {
        Set<String> pred = predicted == null ? Set.of() : new HashSet<>(predicted);
        Set<String> exp = expected == null ? Set.of() : new HashSet<>(expected);
        if (pred.isEmpty() && exp.isEmpty()) return 1.0;
        if (pred.isEmpty() || exp.isEmpty()) return 0.0;

        long tp = pred.stream().filter(exp::contains).count();
        double precision = (double) tp / pred.size();
        double recall = (double) tp / exp.size();
        return (precision + recall) == 0.0 ? 0.0 : (2.0 * precision * recall) / (precision + recall);
    }

    private double computeGroundTruthCompleteness(DiagnosisCandidate c, GroundTruthContext gt) {
        if (gt.expectedEvidence() == null || gt.expectedEvidence().isEmpty()) {
            return computeOnlineCompleteness(c);
        }
        String allOutput = ((c.summary() != null ? c.summary() : "") + " " +
                (c.rootCauseHypotheses() == null ? "" : c.rootCauseHypotheses().toString()) + " " +
                (c.missingEvidence() != null ? c.missingEvidence().toString() : "")).toLowerCase(Locale.ROOT);

        long found = gt.expectedEvidence().stream()
                .filter(e -> allOutput.contains(e.toLowerCase(Locale.ROOT)))
                .count();
        return (double) found / gt.expectedEvidence().size();
    }

    private double computeOnlineCompleteness(DiagnosisCandidate c) {
        int score = 0;
        if (c.summary() != null && !c.summary().isBlank()) score++;
        if (c.rootCauseHypotheses() != null && !c.rootCauseHypotheses().isEmpty()) score++;
        if (c.affectedServices() != null && !c.affectedServices().isEmpty()) score++;
        if (c.recommendedInvestigations() != null && !c.recommendedInvestigations().isEmpty()) score++;
        if (c.missingEvidence() != null && c.limitations() != null) score++;
        return score / 5.0;
    }

    private BigDecimal estimateCost(String modelName, int inputTokens, int outputTokens) {
        if (modelName == null || (inputTokens == 0 && outputTokens == 0)) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        Optional<ModelPricing> pricing = pricingRepository.findByModelName(modelName);
        if (pricing.isEmpty()) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal inCost = pricing.get().getInputPricePer1mTokens()
                .multiply(BigDecimal.valueOf(inputTokens))
                .divide(ONE_MILLION, 6, RoundingMode.HALF_UP);
        BigDecimal outCost = pricing.get().getOutputPricePer1mTokens()
                .multiply(BigDecimal.valueOf(outputTokens))
                .divide(ONE_MILLION, 6, RoundingMode.HALF_UP);
        return inCost.add(outCost);
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
