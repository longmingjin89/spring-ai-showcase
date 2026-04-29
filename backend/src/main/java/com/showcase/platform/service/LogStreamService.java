package com.showcase.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class LogStreamService {

    private static final int MAX_EMITTERS  = 50;
    private static final long TIMEOUT_MS   = 30 * 60 * 1000L; // 30 min

    private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ObjectMapper mapper = new ObjectMapper();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    public SseEmitter register() {
        if (emitters.size() >= MAX_EMITTERS) {
            // Remove oldest dead emitter or reject
            log.warn("Max SSE emitter limit reached ({})", MAX_EMITTERS);
        }

        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);

        Runnable cleanup = () -> emitters.remove(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> {
            log.debug("SSE emitter error: {}", e.getMessage());
            emitters.remove(emitter);
        });

        log.debug("SSE emitter registered, total={}", emitters.size());
        return emitter;
    }

    public void emit(String category, String message, String level) {
        if (emitters.isEmpty()) return;

        String timestamp = LocalTime.now().format(FMT);
        Map<String, String> entry = Map.of(
                "timestamp", timestamp,
                "category",  category,
                "message",   message,
                "level",     level
        );

        String json;
        try {
            json = mapper.writeValueAsString(entry);
        } catch (Exception e) {
            log.warn("Failed to serialize SSE event: {}", e.getMessage());
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().data(json));
            } catch (Exception e) {
                log.debug("SSE send failed, removing emitter: {}", e.getMessage());
                emitters.remove(emitter);
            }
        }
    }
}
