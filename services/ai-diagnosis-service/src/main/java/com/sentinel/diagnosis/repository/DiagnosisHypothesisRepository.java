package com.sentinel.diagnosis.repository;

import com.sentinel.diagnosis.domain.DiagnosisHypothesis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DiagnosisHypothesisRepository extends JpaRepository<DiagnosisHypothesis, UUID> {
    List<DiagnosisHypothesis> findByDiagnosisIdOrderByRankOrderAsc(UUID diagnosisId);
}
