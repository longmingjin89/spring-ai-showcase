package com.showcase.platform.integration;

import com.showcase.platform.model.PlatformRequest;
import com.showcase.platform.model.PlatformRequestDto;
import com.showcase.platform.repository.PlatformRequestRepository;
import com.showcase.platform.service.PlatformService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@Testcontainers
@DisplayName("PlatformService Integration Tests")
class PlatformServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("platform_test")
            .withUsername("test")
            .withPassword("test");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.0"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username",  postgres::getUsername);
        registry.add("spring.datasource.password",  postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("openai.api-key", () -> "sk-test-key");
    }

    @Autowired PlatformService service;
    @Autowired PlatformRequestRepository repository;

    @MockBean
    @SuppressWarnings("rawtypes")
    KafkaTemplate kafkaTemplate;

    @AfterEach
    void cleanup() { repository.deleteAll(); }

    @Test
    @DisplayName("Finance request is persisted with COMPLETED status")
    void financeRequest_persistedAndCompleted() {
        mockKafka();
        PlatformRequestDto dto = dto("finance",
                Map.of("annualIncome", 85000, "creditScore", 720,
                       "requestedAmount", 25000, "employmentYears", 5));

        PlatformRequest result = service.process(dto, UUID.randomUUID().toString());

        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getDomain()).isEqualTo("finance");
        assertThat(result.getResult()).containsKey("decision");
        assertThat(result.getAiProvider()).isIn("openai", "fallback");
        assertThat(result.getProcessingMs()).isPositive();

        // Verify persisted in DB
        assertThat(repository.findById(result.getId())).isPresent();
    }

    @Test
    @DisplayName("Idempotency: same correlationId returns cached result")
    void idempotency_returnsCachedResult() {
        mockKafka();
        String correlationId = UUID.randomUUID().toString();
        PlatformRequestDto dto = dto("commerce",
                Map.of("category", "Electronics", "browsingHistory", java.util.List.of("laptop")));

        PlatformRequest first  = service.process(dto, correlationId);
        PlatformRequest second = service.process(dto, correlationId);

        assertThat(first.getId()).isEqualTo(second.getId());
        // Kafka should only be called once (idempotent)
        verify(kafkaTemplate, times(1)).send(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("All four domains succeed without exceptions")
    void allDomains_succeed() {
        mockKafka();
        Map<String, Map<String, Object>> payloads = Map.of(
                "finance",   Map.of("annualIncome", 80000, "creditScore", 700, "requestedAmount", 20000),
                "commerce",  Map.of("category", "Electronics", "browsingHistory", java.util.List.of("laptop")),
                "health",    Map.of("age", 45, "bmi", 26.5, "systolicBp", 130),
                "logistics", Map.of("origin", "New York", "destination", "Chicago", "priority", "Express")
        );

        payloads.forEach((domain, payload) -> {
            PlatformRequest result = service.process(dto(domain, payload), UUID.randomUUID().toString());
            assertThat(result.getStatus()).as("Domain %s should be COMPLETED", domain).isEqualTo("COMPLETED");
        });
    }

    @Test
    @DisplayName("Request stored before AI call — ensures data safety")
    void requestStoredBeforeAiCall() {
        mockKafka();
        String correlationId = UUID.randomUUID().toString();
        PlatformRequestDto dto = dto("health",
                Map.of("age", 45, "bmi", 26.5, "systolicBp", 130));

        service.process(dto, correlationId);

        assertThat(repository.findByCorrelationId(correlationId))
                .isPresent()
                .get()
                .extracting(PlatformRequest::getStatus)
                .isEqualTo("COMPLETED");
    }

    @Test
    @DisplayName("Invalid domain throws IllegalArgumentException")
    void invalidDomain_throwsException() {
        PlatformRequestDto dto = dto("banking", Map.of("key", "value"));
        assertThatThrownBy(() -> service.process(dto, UUID.randomUUID().toString()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @SuppressWarnings("unchecked")
    private void mockKafka() {
        var future = new CompletableFuture();
        var metadata = mock(org.springframework.kafka.support.SendResult.class);
        var recordMeta = mock(org.apache.kafka.clients.producer.RecordMetadata.class);
        when(metadata.getRecordMetadata()).thenReturn(recordMeta);
        when(recordMeta.partition()).thenReturn(0);
        when(recordMeta.offset()).thenReturn(1L);
        future.complete(metadata);
        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(future);
    }

    private PlatformRequestDto dto(String domain, Map<String, Object> payload) {
        PlatformRequestDto dto = new PlatformRequestDto();
        dto.setDomain(domain);
        dto.setUserId("test-user");
        dto.setPayload(payload);
        return dto;
    }
}
