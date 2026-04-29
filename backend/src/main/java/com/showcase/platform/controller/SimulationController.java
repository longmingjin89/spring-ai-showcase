package com.showcase.platform.controller;

import com.showcase.platform.repository.PlatformRequestRepository;
import com.showcase.platform.service.AiOrchestrator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/simulate")
@RequiredArgsConstructor
@Tag(name = "Simulation", description = "Demo controls for circuit breaker simulation and reset")
public class SimulationController {

    private final AiOrchestrator aiOrchestrator;
    private final PlatformRequestRepository repository;

    @Operation(summary = "Trigger LLM failure to demonstrate circuit breaker")
    @PostMapping("/llm-failure")
    public ResponseEntity<Map<String, String>> breakLlm() {
        aiOrchestrator.setSimulateFailure(true);
        return ResponseEntity.ok(Map.of("status", "LLM failure mode ON", "circuitBreaker", "will OPEN on next request"));
    }

    @Operation(summary = "Restore LLM to healthy state")
    @PostMapping("/llm-restore")
    public ResponseEntity<Map<String, String>> restoreLlm() {
        aiOrchestrator.setSimulateFailure(false);
        return ResponseEntity.ok(Map.of("status", "LLM restored", "circuitBreaker", "CLOSED"));
    }

    @Operation(summary = "Get current simulation state")
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of("llmFailureMode", aiOrchestrator.isSimulatingFailure()));
    }

    @Operation(summary = "Reset all demo data (clear DB requests)")
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        repository.deleteAll();
        aiOrchestrator.setSimulateFailure(false);
        return ResponseEntity.ok(Map.of("status", "reset complete", "message", "All requests cleared, LLM restored"));
    }
}
