package com.showcase.platform.service;

import com.showcase.platform.kafka.EventPublisher;
import com.showcase.platform.model.PlatformRequest;
import com.showcase.platform.model.PlatformRequestDto;
import com.showcase.platform.repository.PlatformRequestRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformService {

    private final PlatformRequestRepository repository;
    private final DomainEvaluator evaluator;
    private final AiOrchestrator aiOrchestrator;
    private final EventPublisher eventPublisher;
    private final LogStreamService logStream;

    @Transactional
    @CircuitBreaker(name = "db", fallbackMethod = "dbFallback")
    @Retry(name = "db")
    public PlatformRequest process(PlatformRequestDto dto, String correlationId) {
        long start = System.currentTimeMillis();
        MDC.put("correlationId", correlationId);
        MDC.put("domain", dto.getDomain());
        MDC.put("userId", dto.getUserId());

        try {
            logStream.emit("REQUEST IN", "POST /api/v1/evaluate", "info");
            logStream.emit("AUTH", "User: " + dto.getUserId() + "  CorrelationId: " + correlationId, "success");

            // Idempotency: return existing result if same correlationId already processed
            return repository.findByCorrelationId(correlationId)
                    .filter(r -> "COMPLETED".equals(r.getStatus()))
                    .map(existing -> {
                        logStream.emit("IDEMPOTENT", "Returning cached result for " + correlationId, "info");
                        log.info("Idempotent request detected correlationId={}", correlationId);
                        return existing;
                    })
                    .orElseGet(() -> doProcess(dto, correlationId, start));

        } finally {
            MDC.clear();
        }
    }

    private PlatformRequest doProcess(PlatformRequestDto dto, String correlationId, long start) {
        PlatformRequest entity = new PlatformRequest();
        entity.setCorrelationId(correlationId);
        entity.setDomain(dto.getDomain());
        entity.setUserId(dto.getUserId());
        entity.setPayload(dto.getPayload());
        entity.setStatus("PROCESSING");
        repository.save(entity);
        log.info("Request saved id={} domain={}", entity.getId(), dto.getDomain());
        logStream.emit("DATABASE", "PostgreSQL write OK ✓  id=" + entity.getId().toString().substring(0, 8), "success");

        Map<String, Object> result = evaluator.evaluate(dto.getDomain(), dto.getPayload());
        entity.setResult(result);

        // Publish Kafka event with correlationId for distributed tracing
        eventPublisher.publish(dto.getDomain(), entity.getId().toString(), correlationId, result);

        // AI call — non-blocking with hard timeout safety net
        AiOrchestrator.AiResult aiResult = callAi(dto, result, correlationId);

        entity.setAiExplanation(aiResult.explanation());
        entity.setAiProvider(aiResult.provider());
        entity.setAiTokens(aiResult.tokens());
        entity.setAiCostUsd(BigDecimal.valueOf(aiResult.costUsd()));
        entity.setCacheHit(aiResult.cacheHit());
        entity.setStatus("COMPLETED");
        entity.setProcessingMs((int) (System.currentTimeMillis() - start));
        repository.save(entity);

        log.info("Request completed id={} provider={} ms={}", entity.getId(), aiResult.provider(), entity.getProcessingMs());
        logStream.emit("RESPONSE OUT", "200 OK  " + entity.getProcessingMs() + "ms  provider=" + aiResult.provider(), "success");
        return entity;
    }

    private AiOrchestrator.AiResult callAi(PlatformRequestDto dto, Map<String, Object> result, String correlationId) {
        try {
            return aiOrchestrator.explain(dto.getDomain(), dto.getPayload(), result).get(7, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.warn("AI hard timeout 7s correlationId={}", correlationId);
            return fallbackAiResult("AI explanation unavailable — timeout");
        } catch (ExecutionException e) {
            log.warn("AI execution failed: {} correlationId={}", e.getCause().getMessage(), correlationId);
            return fallbackAiResult("AI explanation temporarily unavailable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("AI thread interrupted correlationId={}", correlationId);
            return fallbackAiResult("Request interrupted");
        }
    }

    private AiOrchestrator.AiResult fallbackAiResult(String msg) {
        return new AiOrchestrator.AiResult(msg, "fallback", 0, 0.0, 0, false);
    }

    // DB circuit breaker fallback — returns graceful error
    public PlatformRequest dbFallback(PlatformRequestDto dto, String correlationId, Throwable t) {
        log.error("DB circuit breaker open: {}", t.getMessage());
        logStream.emit("DB CIRCUIT", "Database unavailable — circuit breaker OPEN", "error");
        throw new RuntimeException("Service temporarily unavailable — database circuit breaker open");
    }

    public List<PlatformRequest> getRecent() {
        return repository.findTop20ByOrderByCreatedAtDesc();
    }

    public PlatformRequest getById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Request not found: " + id));
    }
}
