package com.showcase.platform.controller;

import com.showcase.platform.model.PlatformRequest;
import com.showcase.platform.model.PlatformRequestDto;
import com.showcase.platform.service.LogStreamService;
import com.showcase.platform.service.PlatformService;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Platform API", description = "Multi-domain AI-powered platform service")
public class PlatformController {

    private final PlatformService platformService;
    private final LogStreamService logStream;

    @Operation(summary = "[DEPRECATED → use /api/v2/evaluate] Submit a domain request")
    @PostMapping("/evaluate")
    @RateLimiter(name = "api")
    @Timed(value = "platform.evaluate", description = "Time taken to evaluate a domain request", extraTags = {"version", "v1"})
    public ResponseEntity<PlatformRequest> evaluate(
            @Valid @RequestBody PlatformRequestDto dto,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal String userId) {
        if (correlationId == null) correlationId = UUID.randomUUID().toString();
        logStream.emit("AUTH", "JWT validated ✓  User: " + userId, "success");
        logStream.emit("AUTH", "CorrelationId: " + correlationId, "info");
        PlatformRequest result = platformService.process(dto, correlationId);
        return ResponseEntity.ok()
                .header("Deprecation", "true")
                .header("Sunset", "2026-12-31")
                .header("Link", "</api/v2/evaluate>; rel=\"successor-version\"")
                .body(result);
    }

    @Operation(summary = "Get recent requests")
    @GetMapping("/requests")
    public ResponseEntity<List<PlatformRequest>> getRecent() {
        return ResponseEntity.ok(platformService.getRecent());
    }

    @Operation(summary = "Get request by ID")
    @GetMapping("/requests/{id}")
    public ResponseEntity<PlatformRequest> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(platformService.getById(id));
    }

    @Operation(summary = "Server-Sent Events log stream")
    @GetMapping(value = "/logs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter logStream() {
        return logStream.register();
    }
}
