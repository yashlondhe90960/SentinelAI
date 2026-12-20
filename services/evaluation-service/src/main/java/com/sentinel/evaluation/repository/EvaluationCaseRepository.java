package com.sentinel.evaluation.repository;

import com.sentinel.evaluation.domain.EvaluationCase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EvaluationCaseRepository extends JpaRepository<EvaluationCase, UUID> {
    List<EvaluationCase> findByDatasetIdOrderByScenarioCodeAsc(UUID datasetId);
}
