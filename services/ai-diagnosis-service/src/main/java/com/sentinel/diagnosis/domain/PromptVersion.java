package com.sentinel.diagnosis.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prompt_versions")
public class PromptVersion {

    @Id
    private UUID id;

    @Column(name = "prompt_key", nullable = false, length = 100)
    private String promptKey;

    @Column(nullable = false, length = 32)
    private String version;

    @Column(name = "role_type", nullable = false, length = 32)
    private String roleType;

    @Column(name = "template_text", nullable = false)
    private String templateText;

    @Column(name = "model_defaults_json")
    private String modelDefaultsJson;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PromptVersion() {}

    public PromptVersion(UUID id, String promptKey, String version, String roleType, String templateText, String modelDefaultsJson, boolean active, String createdBy) {
        this.id = id;
        this.promptKey = promptKey;
        this.version = version;
        this.roleType = roleType;
        this.templateText = templateText;
        this.modelDefaultsJson = modelDefaultsJson;
        this.active = active;
        this.createdBy = createdBy != null ? createdBy : "system";
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getPromptKey() { return promptKey; }
    public String getVersion() { return version; }
    public String getRoleType() { return roleType; }
    public String getTemplateText() { return templateText; }
    public String getModelDefaultsJson() { return modelDefaultsJson; }
    public boolean isActive() { return active; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
