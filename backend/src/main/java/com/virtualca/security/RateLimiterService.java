package com.virtualca.security;

/**
 * Pluggable rate-limiter contract so the default single-node in-memory
 * implementation can be replaced with a distributed store (e.g. Redis)
 * when scaling horizontally.
 */
public interface RateLimiterService {

    record Decision(boolean allowed, long retryAfterSeconds) {}

    Decision tryAcquire(String key, int maxRequestsPerMinute);
}
