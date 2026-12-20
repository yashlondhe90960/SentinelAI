package com.sentinel.diagnosis.repository;

import com.sentinel.diagnosis.domain.Diagnosis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DiagnosisRepository extends JpaRepository<Diagnosis, UUID> {
    List<Diagnosis> findTop50ByOrderByCreatedAtDesc();
    List<Diagnosis> findTop5ByPrimaryServiceAndStatusOrderByCreatedAtDesc(String primaryService, String status);
    List<Diagnosis> findByAnomalyId(UUID anomalyId);
}
