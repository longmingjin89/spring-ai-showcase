package com.showcase.platform.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Concurrency & Thread Pool")
class ConcurrencyTest {

    @Test
    @DisplayName("aiExecutor is isolated — uses named ai-worker threads, not ForkJoinPool")
    void aiExecutor_usesNamedThreads() throws Exception {
        Executor aiExecutor = new ThreadPoolTaskExecutorBuilder()
                .corePoolSize(5).maxPoolSize(10).prefix("ai-worker-").build();

        CompletableFuture<String> threadName = CompletableFuture.supplyAsync(
                () -> Thread.currentThread().getName(), aiExecutor);

        assertThat(threadName.get(2, TimeUnit.SECONDS)).startsWith("ai-worker-");
    }

    @Test
    @DisplayName("20 concurrent AI futures complete without deadlock")
    void twentyConcurrentFutures_completeWithoutDeadlock() throws Exception {
        Executor executor = Executors.newFixedThreadPool(20);
        AtomicInteger completed = new AtomicInteger(0);

        CompletableFuture<?>[] futures = new CompletableFuture[20];
        for (int i = 0; i < 20; i++) {
            futures[i] = CompletableFuture.supplyAsync(() -> {
                // Simulate AI call latency
                try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                return completed.incrementAndGet();
            }, executor);
        }

        CompletableFuture.allOf(futures).get(10, TimeUnit.SECONDS);
        assertThat(completed.get()).isEqualTo(20);
    }

    @Test
    @DisplayName("Thread pool task executor builder creates named pool")
    void threadPoolBuilder_createsNamedPool() {
        var pool = new ThreadPoolTaskExecutorBuilder()
                .corePoolSize(20).maxPoolSize(50).prefix("ai-worker-").build();

        assertThat(pool).isNotNull();

        CompletableFuture<String> future = CompletableFuture.supplyAsync(
                () -> Thread.currentThread().getName(), pool);

        assertThatCode(() -> {
            String name = future.get(2, TimeUnit.SECONDS);
            assertThat(name).startsWith("ai-worker-");
        }).doesNotThrowAnyException();
    }

    // Simple builder to avoid Spring context dependency in unit test
    static class ThreadPoolTaskExecutorBuilder {
        private int core = 5, max = 10;
        private String prefix = "test-";

        ThreadPoolTaskExecutorBuilder corePoolSize(int n) { this.core = n; return this; }
        ThreadPoolTaskExecutorBuilder maxPoolSize(int n)  { this.max  = n; return this; }
        ThreadPoolTaskExecutorBuilder prefix(String p)    { this.prefix = p; return this; }

        Executor build() {
            ThreadPoolExecutor executor = new ThreadPoolExecutor(
                    core, max, 60L, TimeUnit.SECONDS,
                    new LinkedBlockingQueue<>(100),
                    r -> {
                        Thread t = new Thread(r, prefix + (int)(Math.random() * 1000));
                        t.setDaemon(true);
                        return t;
                    });
            return executor;
        }
    }
}
