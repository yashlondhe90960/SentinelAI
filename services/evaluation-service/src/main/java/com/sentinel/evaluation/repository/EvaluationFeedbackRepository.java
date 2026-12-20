package com.sentinel.evaluation.repository;

import com.sentinel.evaluation.domain.EvaluationFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface EvaluationFeedbackRepository extends JpaRepository<EvaluationFeedback, UUID> {}
