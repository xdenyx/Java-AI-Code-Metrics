package com.research.tasktracker.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-user sliding window rate limiter for creation endpoints.
 */
@Service
public class RateLimitService {

    private volatile int maxRequests;
    private volatile long windowMillis;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimitService(@Value("${app.ratelimit.max-requests:600}") int maxRequests,
                            @Value("${app.ratelimit.window-seconds:60}") long windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowSeconds * 1000L;
    }

    /**
     * Tries to consume one request for the user. Returns 0 when allowed, otherwise the
     * number of seconds after which the user may retry (at least 1).
     */
    public long tryAcquire(String user, long nowMillis) {
        Deque<Long> deque = hits.computeIfAbsent(user, k -> new ArrayDeque<Long>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= nowMillis - windowMillis) {
                deque.pollFirst();
            }
            if (deque.size() >= maxRequests) {
                long waitMs = deque.peekFirst() + windowMillis - nowMillis;
                return Math.max(1L, (waitMs + 999L) / 1000L);
            }
            deque.addLast(nowMillis);
            return 0L;
        }
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    public void setMaxRequests(int maxRequests) {
        this.maxRequests = maxRequests;
    }

    public long getWindowMillis() {
        return windowMillis;
    }

    public void setWindowMillis(long windowMillis) {
        this.windowMillis = windowMillis;
    }

    public void clear() {
        hits.clear();
    }
}
