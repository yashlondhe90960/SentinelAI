package com.sentinel.simulator;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ScenarioGeneratorTest {

    @Test
    void shouldGenerateDeterministicOutputForSameSeed() {
        Instant fixed = Instant.parse("2026-12-20T10:00:00Z");
        var batch1 = new ScenarioGenerator(42L).generateTick("cascading-failure", "prod", fixed);
        var batch2 = new ScenarioGenerator(42L).generateTick("cascading-failure", "prod", fixed);

        assertThat(batch1.logs()).isEqualTo(batch2.logs());
        assertThat(batch1.metrics()).isEqualTo(batch2.metrics());
        assertThat(batch1.traces()).isEqualTo(batch2.traces());
        assertThat(batch1.traces()).hasSize(3);
    }

    @Test
    void shouldSimulateAllFiveServicesInNormalScenario() {
        var batch = new ScenarioGenerator(7L).generateTick("normal", "prod", Instant.now());
        assertThat(batch.logs()).hasSize(5);
        assertThat(batch.traces()).hasSize(5);
    }
}
