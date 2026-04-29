package com.showcase.platform.kafka;

import com.showcase.platform.model.DlqEvent;
import com.showcase.platform.repository.DlqEventRepository;
import com.showcase.platform.service.LogStreamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final LogStreamService logStream;
    private final DlqEventRepository dlqEventRepository;

    public void publish(String domain, String requestId, String correlationId, Map<String, Object> result) {
        String topic = domain.toLowerCase() + ".events";
        Map<String, Object> event = Map.of(
                "requestId",     requestId,
                "correlationId", correlationId,   // distributed tracing
                "domain",        domain,
                "result",        result
        );

        kafkaTemplate.send(topic, requestId, event)
                .whenComplete((r, ex) -> {
                    if (ex == null) {
                        long offset    = r.getRecordMetadata().offset();
                        int  partition = r.getRecordMetadata().partition();
                        logStream.emit("KAFKA", "→ " + topic + " published ✓", "success");
                        logStream.emit("KAFKA", "partition: " + partition + "  offset: " + offset, "info");
                        log.info("Kafka published topic={} partition={} offset={}", topic, partition, offset);
                    } else {
                        log.error("Kafka publish failed topic={}", topic, ex);
                        logStream.emit("KAFKA", "⚠ publish failed → DLQ", "error");
                        persistToDlq(topic, event, ex.getMessage());
                    }
                });
    }

    private void persistToDlq(String topic, Map<String, Object> payload, String error) {
        try {
            DlqEvent dlq = new DlqEvent();
            dlq.setTopic(topic);
            dlq.setPayload(payload);
            dlq.setError(error);
            dlqEventRepository.save(dlq);
            log.info("DLQ event saved topic={}", topic);
        } catch (Exception e) {
            log.error("Failed to persist DLQ event", e);
        }
    }
}
