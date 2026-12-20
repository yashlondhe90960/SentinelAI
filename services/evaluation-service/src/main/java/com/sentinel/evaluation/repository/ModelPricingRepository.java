package com.sentinel.evaluation.repository;

import com.sentinel.evaluation.domain.ModelPricing;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ModelPricingRepository extends JpaRepository<ModelPricing, UUID> {
    Optional<ModelPricing> findByModelName(String modelName);
}
