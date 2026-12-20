package com.sentinel.observability.repository;

import com.sentinel.observability.domain.Anomaly;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AnomalyRepository extends JpaRepository<Anomaly, UUID> {
    List<Anomaly> findByDetectedAtAfterOrderByDetectedAtDesc(Instant since);
    List<Anomaly> findByServiceNameAndLifecycleStatusNot(String serviceName, String excludedStatus);
    List<Anomaly> findByServiceNameAndDetectedAtAfterOrderByDetectedAtDesc(String serviceName, Instant since);
    List<Anomaly> findTop100ByOrderByDetectedAtDesc();
}
