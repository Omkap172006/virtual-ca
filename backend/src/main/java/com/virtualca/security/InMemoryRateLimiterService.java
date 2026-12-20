package com.virtualca.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe fixed-window in-memory rate limiter.
 * <p>
 * Limitation: counters are local to a single JVM instance. In horizontally scaled
 * deployments, replace this bean with a distributed implementation (e.g. Redis).
 * </p>
 */
@Component
public class InMemoryRateLimiterService implements RateLimiterService {

    private static final long WINDOW_SECONDS = 60L;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private static final class Window {
        final long windowStartEpochSec;
        final AtomicInteger count;

        Window(long windowStartEpochSec) {
            this.windowStartEpochSec = windowStartEpochSec;
            this.count = new AtomicInteger(0);
        }
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    public Decision tryAcquire(String key, int maxRequestsPerMinute) {
        if (maxRequestsPerMinute <= 0) {
            return new Decision(true, 0);
        }
        long now = Instant.now().getEpochSecond();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(e -> now - e.getValue().windowStartEpochSec >= WINDOW_SECONDS);
        }

        Window window = windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStartEpochSec >= WINDOW_SECONDS) {
                return new Window(now);
            }
            return existing;
        });

        int current = window.count.incrementAndGet();
        if (current <= maxRequestsPerMinute) {
            return new Decision(true, 0);
        }
        long elapsed = Math.max(0, now - window.windowStartEpochSec);
        long retryAfter = Math.max(1, WINDOW_SECONDS - elapsed);
        return new Decision(false, retryAfter);
    }

    public void reset() {
        windows.clear();
    }
}
