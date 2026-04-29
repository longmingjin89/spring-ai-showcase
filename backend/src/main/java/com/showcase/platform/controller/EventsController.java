package com.showcase.platform.controller;

import com.showcase.platform.kafka.EventConsumer;
import com.showcase.platform.model.DlqEvent;
import com.showcase.platform.repository.DlqEventRepository;
import com.showcase.platform.repository.PlatformRequestRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
@Tag(name = "Events", description = "Kafka event stream and system stats")
public class EventsController {

    private final EventConsumer eventConsumer;
    private final PlatformRequestRepository repository;
    private final DlqEventRepository dlqEventRepository;

    @Operation(summary = "Get recent Kafka events consumed")
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getEvents(
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(eventConsumer.getRecentEvents(limit));
    }

    @Operation(summary = "Get Dead Letter Queue events (Kafka publish failures)")
    @GetMapping("/dlq")
    public ResponseEntity<List<Map<String, Object>>> getDlq() {
        List<Map<String, Object>> result = dlqEventRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(20)
                .map(e -> Map.<String, Object>of(
                        "id",          e.getId().toString(),
                        "topic",       e.getTopic() != null ? e.getTopic() : "",
                        "error",       e.getError() != null ? e.getError() : "",
                        "retryCount",  e.getRetryCount(),
                        "createdAt",   e.getCreatedAt().toString()
                ))
                .collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get system statistics")
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        var all = repository.findTop20ByOrderByCreatedAtDesc();
        long completed = all.stream().filter(r -> "COMPLETED".equals(r.getStatus())).count();
        double avgMs = all.stream()
                .filter(r -> r.getProcessingMs() != null)
                .mapToInt(r -> r.getProcessingMs()).average().orElse(0);
        double totalCost = all.stream()
                .filter(r -> r.getAiCostUsd() != null)
                .mapToDouble(r -> r.getAiCostUsd().doubleValue()).sum();
        int totalTokens = all.stream()
                .filter(r -> r.getAiTokens() != null)
                .mapToInt(r -> r.getAiTokens()).sum();

        return ResponseEntity.ok(Map.of(
                "totalRequests", all.size(),
                "completedRequests", completed,
                "avgProcessingMs", Math.round(avgMs),
                "totalAiCostUsd", String.format("%.4f", totalCost),
                "totalAiTokens", totalTokens
        ));
    }
}
