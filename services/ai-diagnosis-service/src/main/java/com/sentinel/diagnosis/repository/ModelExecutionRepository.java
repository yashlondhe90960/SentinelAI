package com.sentinel.diagnosis.repository;

import com.sentinel.diagnosis.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ModelExecutionRepository extends JpaRepository<ModelExecution, UUID> {}
