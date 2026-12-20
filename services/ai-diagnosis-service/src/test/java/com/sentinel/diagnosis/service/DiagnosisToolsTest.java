package com.sentinel.diagnosis.service;

import com.sentinel.diagnosis.domain.Diagnosis;
import com.sentinel.diagnosis.repository.DiagnosisRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DiagnosisToolsTest {

    @Mock private DiagnosisRepository diagnosisRepository;

    @Test
    void shouldRejectInvalidServiceName() {
        DiagnosisTools tools = new DiagnosisTools("http://localhost:8081", "http://localhost:8082", diagnosisRepository);
        assertThatThrownBy(() -> tools.getHistoricalDiagnoses("payment-service; DROP TABLE diagnoses"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnBoundedHistoricalDiagnoses() {
        DiagnosisTools tools = new DiagnosisTools("http://localhost:8081", "http://localhost:8082", diagnosisRepository);
        Diagnosis past = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), null, null, "payment-service",
                "Past HikariCP exhaustion", "HIGH", "[\"payment-service\"]", "[]", "[]", "COMPLETED"
        );
        when(diagnosisRepository.findTop5ByPrimaryServiceAndStatusOrderByCreatedAtDesc("payment-service", "COMPLETED"))
                .thenReturn(List.of(past));

        var history = tools.getHistoricalDiagnoses("payment-service");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("summary")).isEqualTo("Past HikariCP exhaustion");
    }
}
