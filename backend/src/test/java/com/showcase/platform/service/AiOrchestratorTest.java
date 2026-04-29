package com.showcase.platform.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AiOrchestrator")
class AiOrchestratorTest {

    @Mock
    private LogStreamService logStream;

    private AiOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        orchestrator = new AiOrchestrator("sk-test-key", "gpt-4o", logStream);
    }

    @Test
    @DisplayName("Simulate failure → fallback result within timeout")
    void simulateFailure_returnsFallback() throws Exception {
        orchestrator.setSimulateFailure(true);

        CompletableFuture<AiOrchestrator.AiResult> future =
                orchestrator.fallbackExplain("finance", Map.of(), Map.of(),
                        new RuntimeException("test"));

        AiOrchestrator.AiResult result = future.get(1, TimeUnit.SECONDS);
        assertThat(result.provider()).isEqualTo("fallback");
        assertThat(result.tokens()).isZero();
        assertThat(result.explanation()).isNotEmpty();
    }

    @Test
    @DisplayName("Fallback result has correct structure")
    void fallbackResult_hasCorrectStructure() throws Exception {
        var result = orchestrator.fallbackExplain(
                "commerce", Map.of(), Map.of(), new RuntimeException("timeout")).get();

        assertThat(result.provider()).isEqualTo("fallback");
        assertThat(result.costUsd()).isZero();
        assertThat(result.cacheHit()).isFalse();
        assertThat(result.explanation()).isNotBlank();
    }

    @Test
    @DisplayName("setSimulateFailure toggles state correctly")
    void simulateFailureToggle() {
        assertThat(orchestrator.isSimulatingFailure()).isFalse();
        orchestrator.setSimulateFailure(true);
        assertThat(orchestrator.isSimulatingFailure()).isTrue();
        orchestrator.setSimulateFailure(false);
        assertThat(orchestrator.isSimulatingFailure()).isFalse();
    }
}
