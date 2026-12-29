package com.shritej.shortener.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * In-memory token bucket per key (client IP). Capacity = refill per minute; tokens refill continuously.
 * Per-instance: behind several instances use a Redis-based limiter (see AGENTS.md roadmap).
 * Buckets untouched for 10 minutes are evicted lazily to bound memory.
 */
public class RateLimiter {
    private record Bucket(double tokens, long lastNanos) {}

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final double capacity;
    private final double perNano;
    private final LongSupplier nanoTime;

    public RateLimiter(int perMinute, LongSupplier nanoTime) {
        this.capacity = perMinute;
        this.perNano = perMinute / 60_000_000_000.0;
        this.nanoTime = nanoTime;
    }

    public boolean tryAcquire(String key) {
        long now = nanoTime.getAsLong();
        boolean[] ok = {false};
        buckets.compute(key, (k, b) -> {
            double tokens = b == null ? capacity : Math.min(capacity, b.tokens() + (now - b.lastNanos()) * perNano);
            if (tokens >= 1) {
                ok[0] = true;
                tokens -= 1;
            }
            return new Bucket(tokens, now);
        });
        if (buckets.size() > 10_000) buckets.entrySet().removeIf(e -> now - e.getValue().lastNanos() > 600_000_000_000L);
        return ok[0];
    }
}
