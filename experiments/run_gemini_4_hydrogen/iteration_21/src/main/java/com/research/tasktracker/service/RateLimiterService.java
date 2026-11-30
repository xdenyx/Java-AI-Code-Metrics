package com.research.tasktracker.service;

import com.research.tasktracker.exception.RateLimitExceededException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RateLimiterService {

    private static final String TASK_CREATION_OP = "TASK_CREATION";
    private static final String COMMENT_CREATION_OP = "COMMENT_CREATION";

    private final Clock clock;
    private final int taskCreationMaxRequests;
    private final long taskCreationWindowSeconds;
    private final int commentCreationMaxRequests;
    private final long commentCreationWindowSeconds;
    private final ConcurrentHashMap<String, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();

    @Autowired
    public RateLimiterService(
            @Value("${app.rate-limit.task-creation.max-requests:30}") int taskCreationMaxRequests,
            @Value("${app.rate-limit.task-creation.window-seconds:60}") long taskCreationWindowSeconds,
            @Value("${app.rate-limit.comment-creation.max-requests:30}") int commentCreationMaxRequests,
            @Value("${app.rate-limit.comment-creation.window-seconds:60}") long commentCreationWindowSeconds) {
        this(
                Clock.systemUTC(),
                taskCreationMaxRequests,
                taskCreationWindowSeconds,
                commentCreationMaxRequests,
                commentCreationWindowSeconds
        );
    }

    public RateLimiterService(
            Clock clock,
            int taskCreationMaxRequests,
            long taskCreationWindowSeconds,
            int commentCreationMaxRequests,
            long commentCreationWindowSeconds) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required");
        }
        if (taskCreationMaxRequests <= 0 || taskCreationWindowSeconds <= 0) {
            throw new IllegalArgumentException("Task creation rate limit must be positive");
        }
        if (commentCreationMaxRequests <= 0 || commentCreationWindowSeconds <= 0) {
            throw new IllegalArgumentException("Comment creation rate limit must be positive");
        }
        this.clock = clock;
        this.taskCreationMaxRequests = taskCreationMaxRequests;
        this.taskCreationWindowSeconds = taskCreationWindowSeconds;
        this.commentCreationMaxRequests = commentCreationMaxRequests;
        this.commentCreationWindowSeconds = commentCreationWindowSeconds;
    }

    public void checkTaskCreationLimit(String principal) {
        checkLimit(TASK_CREATION_OP, principal, taskCreationMaxRequests, taskCreationWindowSeconds);
    }

    public void checkCommentCreationLimit(String principal) {
        checkLimit(COMMENT_CREATION_OP, principal, commentCreationMaxRequests, commentCreationWindowSeconds);
    }

    public int getRemainingTaskCreationQuota(String principal) {
        return getRemainingQuota(TASK_CREATION_OP, principal, taskCreationMaxRequests, taskCreationWindowSeconds);
    }

    public int getRemainingCommentCreationQuota(String principal) {
        return getRemainingQuota(COMMENT_CREATION_OP, principal, commentCreationMaxRequests, commentCreationWindowSeconds);
    }

    public void clear() {
        requestTimestamps.clear();
    }

    private void checkLimit(String operation, String principal, int maxRequests, long windowSeconds) {
        String key = buildBucketKey(operation, principal);
        Deque<Instant> timestamps = requestTimestamps.computeIfAbsent(key, k -> new ArrayDeque<>());
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(windowSeconds);

        synchronized (timestamps) {
            evictExpired(timestamps, cutoff);
            if (timestamps.size() >= maxRequests) {
                Instant oldest = timestamps.peekFirst();
                long retryAfterSeconds = 1L;
                if (oldest != null) {
                    Instant resetAt = oldest.plusSeconds(windowSeconds);
                    long secondsRemaining = Duration.between(now, resetAt).getSeconds();
                    retryAfterSeconds = Math.max(1L, secondsRemaining);
                }
                throw new RateLimitExceededException(
                        "Rate limit exceeded for " + operation + ": maximum " + maxRequests
                                + " requests per " + windowSeconds + " seconds",
                        retryAfterSeconds
                );
            }
            timestamps.addLast(now);
        }
    }

    private int getRemainingQuota(String operation, String principal, int maxRequests, long windowSeconds) {
        String key = buildBucketKey(operation, principal);
        Deque<Instant> timestamps = requestTimestamps.get(key);
        if (timestamps == null) {
            return maxRequests;
        }
        Instant cutoff = clock.instant().minusSeconds(windowSeconds);
        synchronized (timestamps) {
            evictExpired(timestamps, cutoff);
            return Math.max(0, maxRequests - timestamps.size());
        }
    }

    private void evictExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.pollFirst();
        }
    }

    private String buildBucketKey(String operation, String principal) {
        String normalizedPrincipal = (principal != null && !principal.trim().isEmpty())
                ? principal.trim().toLowerCase()
                : "anonymous";
        return operation + ":" + normalizedPrincipal;
    }
}