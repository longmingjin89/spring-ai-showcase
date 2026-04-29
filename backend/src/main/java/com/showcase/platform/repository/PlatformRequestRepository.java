package com.showcase.platform.repository;

import com.showcase.platform.model.PlatformRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlatformRequestRepository extends JpaRepository<PlatformRequest, UUID> {

    List<PlatformRequest> findTop20ByOrderByCreatedAtDesc();

    List<PlatformRequest> findByDomainOrderByCreatedAtDesc(String domain);

    Optional<PlatformRequest> findByCorrelationId(String correlationId);

    @Query("""
           SELECT r.domain, COUNT(r), AVG(r.processingMs)
           FROM PlatformRequest r
           GROUP BY r.domain
           """)
    List<Object[]> aggregateByDomain();

    @Query("""
           SELECT COUNT(r), AVG(r.processingMs),
                  SUM(CASE WHEN r.aiProvider = 'openai' THEN 1 ELSE 0 END),
                  SUM(COALESCE(r.aiTokens, 0))
           FROM PlatformRequest r
           WHERE r.status = 'COMPLETED'
           """)
    Object[] aggregateStats();
}
