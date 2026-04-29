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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v2")
@RequiredArgsConstructor
@Tag(name = "Platform API v2", description = "v2 — enhanced response with metadata envelope")
public class PlatformControllerV2 {

    private final PlatformService platformService;
    private final LogStreamService logStream;

    @Operation(summary = "v2: Evaluate with metadata envelope")
    @PostMapping("/evaluate")
    @RateLimiter(name = "api")
    @Timed(value = "platform.evaluate", description = "Time taken to evaluate a domain request", extraTags = {"version", "v2"})
    public ResponseEntity<ApiResponse<PlatformRequest>> evaluate(
            @Valid @RequestBody PlatformRequestDto dto,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal String userId) {
        if (correlationId == null) correlationId = UUID.randomUUID().toString();
        logStream.emit("AUTH", "JWT validated ✓  User: " + userId + " [v2]", "success");
        PlatformRequest result = platformService.process(dto, correlationId);
        return ResponseEntity.ok(ApiResponse.ok(result, correlationId));
    }

    @Operation(summary = "v2: Get recent requests with metadata")
    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<List<PlatformRequest>>> getRecent() {
        List<PlatformRequest> data = platformService.getRecent();
        return ResponseEntity.ok(ApiResponse.ok(data, null));
    }

    public record ApiResponse<T>(String version, String correlationId, String status, T data) {
        static <T> ApiResponse<T> ok(T data, String correlationId) {
            return new ApiResponse<>("v2", correlationId, "success", data);
        }
    }
}
