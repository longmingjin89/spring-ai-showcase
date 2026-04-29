package com.showcase.platform.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "requests")
@Data
@NoArgsConstructor
public class PlatformRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "correlation_id", nullable = false)
    private String correlationId;

    @Column(nullable = false)
    private String domain;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> result;

    @Column(name = "ai_explanation", columnDefinition = "TEXT")
    private String aiExplanation;

    @Column(name = "ai_provider")
    private String aiProvider;

    @Column(name = "ai_tokens")
    private Integer aiTokens;

    @Column(name = "ai_cost_usd")
    private BigDecimal aiCostUsd;

    @Column(name = "processing_ms")
    private Integer processingMs;

    @Column(name = "cache_hit")
    private Boolean cacheHit = false;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
}
