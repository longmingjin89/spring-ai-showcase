package com.showcase.platform.kafka;

import com.showcase.platform.service.LogStreamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventConsumer {

    private final LogStreamService logStream;
    private final CopyOnWriteArrayList<Map<String, Object>> recentEvents = new CopyOnWriteArrayList<>();
    private final Set<String> processedOffsets = Collections.synchronizedSet(new LinkedHashSet<>());

    @KafkaListener(
            topics = {"finance.events", "commerce.events", "health.events", "logistics.events"},
            groupId = "platform-consumer")
    public void consume(Map<String, Object> event, ConsumerRecord<?, ?> record) {
        // Idempotency: skip if already processed (protect against replay on restart)
        String offsetKey = record.topic() + "-" + record.partition() + "-" + record.offset();
        if (processedOffsets.contains(offsetKey)) {
            log.debug("Skipping duplicate event {}", offsetKey);
            return;
        }

        try {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("topic",         record.topic());
            entry.put("partition",     record.partition());
            entry.put("offset",        record.offset());
            entry.put("domain",        event.getOrDefault("domain", "unknown"));
            entry.put("requestId",     event.getOrDefault("requestId", ""));
            entry.put("correlationId", event.getOrDefault("correlationId", ""));
            entry.put("timestamp",     java.time.Instant.now().toString());

            recentEvents.add(0, entry);
            if (recentEvents.size() > 100) recentEvents.remove(recentEvents.size() - 1);

            processedOffsets.add(offsetKey);
            if (processedOffsets.size() > 1000) {
                // Remove oldest entry to prevent unbounded growth
                processedOffsets.remove(processedOffsets.iterator().next());
            }

            logStream.emit("KAFKA CONSUMER",
                    "← " + record.topic() + " p=" + record.partition() + " o=" + record.offset(), "success");
            log.info("Kafka event consumed topic={} partition={} offset={}", record.topic(), record.partition(), record.offset());

        } catch (Exception e) {
            log.error("Error processing Kafka event topic={} offset={}: {}", record.topic(), record.offset(), e.getMessage());
        }
    }

    public List<Map<String, Object>> getRecentEvents(int limit) {
        return Collections.unmodifiableList(
                recentEvents.subList(0, Math.min(limit, recentEvents.size())));
    }
}
