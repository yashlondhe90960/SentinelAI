package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "model_pricing")
public class ModelPricing {

    @Id
    private UUID id;

    @Column(name = "model_name", nullable = false, unique = true, length = 100)
    private String modelName;

    @Column(name = "input_price_per_1m_tokens", nullable = false, precision = 10, scale = 4)
    private BigDecimal inputPricePer1mTokens;

    @Column(name = "output_price_per_1m_tokens", nullable = false, precision = 10, scale = 4)
    private BigDecimal outputPricePer1mTokens;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ModelPricing() {}

    public ModelPricing(UUID id, String modelName, BigDecimal inputPricePer1mTokens, BigDecimal outputPricePer1mTokens) {
        this.id = id;
        this.modelName = modelName;
        this.inputPricePer1mTokens = inputPricePer1mTokens;
        this.outputPricePer1mTokens = outputPricePer1mTokens;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getModelName() { return modelName; }
    public BigDecimal getInputPricePer1mTokens() { return inputPricePer1mTokens; }
    public BigDecimal getOutputPricePer1mTokens() { return outputPricePer1mTokens; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updatePricing(BigDecimal inputPrice, BigDecimal outputPrice) {
        this.inputPricePer1mTokens = inputPrice;
        this.outputPricePer1mTokens = outputPrice;
        this.updatedAt = Instant.now();
    }
}
