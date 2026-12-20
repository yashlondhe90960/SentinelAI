package com.sentinel.diagnosis.repository;

import com.sentinel.diagnosis.domain.DiagnosisRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DiagnosisRecommendationRepository extends JpaRepository<DiagnosisRecommendation, UUID> {
    List<DiagnosisRecommendation> findByDiagnosisIdOrderByPriorityOrderAsc(UUID diagnosisId);
}
