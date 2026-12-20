package com.sentinel.evaluation.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluation_datasets")
public class EvaluationDataset {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(nullable = false, length = 32)
    private String version;

    @Column
    private String description;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EvaluationDataset() {}

    public EvaluationDataset(UUID id, String name, String version, String description, String createdBy) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.description = description;
        this.createdBy = createdBy != null ? createdBy : "system";
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getVersion() { return version; }
    public String getDescription() { return description; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
