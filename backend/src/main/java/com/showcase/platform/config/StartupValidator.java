package com.showcase.platform.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartupValidator {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void validate() {
        validateDatabase();
        log.info("Startup validation passed — service ready to accept requests");
    }

    private void validateDatabase() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result == null || result != 1) throw new IllegalStateException("DB health check returned unexpected value");
            log.info("Database connectivity verified ✓");
        } catch (Exception e) {
            log.error("Database connectivity check FAILED: {}", e.getMessage());
            throw new IllegalStateException("Cannot start: database is not reachable", e);
        }
    }
}
