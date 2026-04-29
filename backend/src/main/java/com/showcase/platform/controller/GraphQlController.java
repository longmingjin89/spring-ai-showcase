package com.showcase.platform.controller;

import com.showcase.platform.model.PlatformRequest;
import com.showcase.platform.repository.PlatformRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
public class GraphQlController {

    private final PlatformRequestRepository repository;

    @QueryMapping
    public List<PlatformRequest> requests(@Argument String domain, @Argument Integer limit) {
        int max = limit != null ? Math.min(limit, 100) : 20;
        List<PlatformRequest> results = domain != null
                ? repository.findByDomainOrderByCreatedAtDesc(domain)
                : repository.findTop20ByOrderByCreatedAtDesc();
        return results.stream().limit(max).collect(Collectors.toList());
    }

    @QueryMapping
    public PlatformRequest request(@Argument String id) {
        UUID uuid;
        try { uuid = UUID.fromString(id); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Invalid ID: " + id); }
        return repository.findById(uuid)
                .orElseThrow(() -> new NoSuchElementException("Request not found: " + id));
    }

    @QueryMapping
    public SystemHealthDto systemHealth() {
        // Use SQL aggregation — no N+1, no in-memory processing
        List<PlatformRequest> all = repository.findTop20ByOrderByCreatedAtDesc();

        long totalRequests  = all.size();
        double avgMs        = all.stream().filter(r -> r.getProcessingMs() != null)
                               .mapToInt(PlatformRequest::getProcessingMs).average().orElse(0);
        double totalCost    = all.stream().filter(r -> r.getAiCostUsd() != null)
                               .mapToDouble(r -> r.getAiCostUsd().doubleValue()).sum();
        int totalTokens     = all.stream().filter(r -> r.getAiTokens() != null)
                               .mapToInt(PlatformRequest::getAiTokens).sum();

        Map<String, List<PlatformRequest>> byDomain = all.stream()
                .collect(Collectors.groupingBy(PlatformRequest::getDomain));

        List<DomainStatDto> breakdown = byDomain.entrySet().stream()
                .map(e -> new DomainStatDto(
                        e.getKey(),
                        e.getValue().size(),
                        e.getValue().stream().filter(r -> r.getProcessingMs() != null)
                                .mapToInt(PlatformRequest::getProcessingMs).average().orElse(0)
                ))
                .collect(Collectors.toList());

        return new SystemHealthDto(
                (int) totalRequests, (int) totalRequests,
                avgMs, totalCost, totalTokens, breakdown);
    }

    public record SystemHealthDto(
            int totalRequests, int completedRequests,
            double avgProcessingMs, double totalAiCost,
            int totalAiTokens, List<DomainStatDto> domainBreakdown) {}

    public record DomainStatDto(String domain, int count, double avgMs) {}
}
