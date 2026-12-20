package com.sentinel.evaluation.repository;

import com.sentinel.evaluation.domain.EvaluationRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EvaluationRunRepository extends JpaRepository<EvaluationRun, UUID> {
    List<EvaluationRun> findTop50ByOrderByStartedAtDesc();
}
