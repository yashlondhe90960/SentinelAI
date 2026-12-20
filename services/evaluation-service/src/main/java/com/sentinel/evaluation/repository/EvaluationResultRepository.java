package com.sentinel.evaluation.repository;

import com.sentinel.evaluation.domain.EvaluationResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EvaluationResultRepository extends JpaRepository<EvaluationResult, UUID> {
    List<EvaluationResult> findByRunIdOrderByScenarioCodeAscRepetitionIndexAsc(UUID runId);
    List<EvaluationResult> findTop100ByOrderByEvaluatedAtDesc();
}
