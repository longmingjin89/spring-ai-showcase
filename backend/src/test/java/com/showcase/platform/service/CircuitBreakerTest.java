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
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Circuit Breaker & Resilience")
class CircuitBreakerTest {

    @Mock LogStreamService logStream;
    private AiOrchestrator orchestrator;
    private Executor executor;

    @BeforeEach
    void setUp() {
        executor = Executors.newFixedThreadPool(10);
        orchestrator = new AiOrchestrator("sk-test", "gpt-4o", logStream, executor);
    }

    @Test
    @DisplayName("Fallback returns immediately — does not throw")
    void fallback_returnsImmediately() throws Exception {
        var result = orchestrator.fallbackExplain(
                "finance", Map.of(), Map.of(),
                new RuntimeException("simulated timeout")).get();

        assertThat(result.provider()).isEqualTo("fallback");
        assertThat(result.tokens()).isZero();
        assertThat(result.costUsd()).isZero();
        assertThat(result.explanation()).isNotBlank();
    }

    @Test
    @DisplayName("Simulate failure mode ON — future completes exceptionally")
    void simulateFailure_futureCompletesExceptionally() {
        orchestrator.setSimulateFailure(true);

        CompletableFuture<AiOrchestrator.AiResult> future =
                orchestrator.explain("finance", Map.of(), Map.of());

        // Should complete exceptionally (timeout or runtime exception)
        assertThatThrownBy(() -> future.get())
                .isInstanceOf(ExecutionException.class);
    }

    @Test
    @DisplayName("Simulate failure OFF — returns normally callable future")
    void simulateFailureOff_futureIsCallable() {
        orchestrator.setSimulateFailure(false);
        assertThat(orchestrator.isSimulatingFailure()).isFalse();

        // Future is created (may fail due to test API key, but is not immediately exceptional)
        CompletableFuture<AiOrchestrator.AiResult> future =
                orchestrator.explain("commerce", Map.of(), Map.of());
        assertThat(future).isNotNull();
        future.cancel(true); // cancel to avoid actual API call in unit test
    }

    @Test
    @DisplayName("Fallback result has zero cost — no API charge")
    void fallback_hasZeroCost() throws Exception {
        var result = orchestrator.fallbackExplain(
                "health", Map.of(), Map.of(),
                new RuntimeException("network error")).get();

        assertThat(result.costUsd()).isZero();
        assertThat(result.tokens()).isZero();
        assertThat(result.latencyMs()).isZero();
    }

    @Test
    @DisplayName("Toggle simulate failure twice — state is consistent")
    void toggleSimulateFailure_stateConsistent() {
        assertThat(orchestrator.isSimulatingFailure()).isFalse();
        orchestrator.setSimulateFailure(true);
        assertThat(orchestrator.isSimulatingFailure()).isTrue();
        orchestrator.setSimulateFailure(false);
        assertThat(orchestrator.isSimulatingFailure()).isFalse();
    }
}
