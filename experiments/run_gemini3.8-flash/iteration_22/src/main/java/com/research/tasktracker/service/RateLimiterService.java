package com.research.tasktracker.service;

import com.research.tasktracker.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class RateLimiterService {

    private int taskLimit;
    private int commentLimit;
    private int windowSeconds;

    private final Map<String, Deque<Long>> requestLogs = new ConcurrentHashMap<String, Deque<Long>>();

    public RateLimiterService(
            @Value("${rate.limit.task.limit:100000}") int taskLimit,
            @Value("${rate.limit.comment.limit:100000}") int commentLimit,
            @Value("${rate.limit.window-seconds:60}") int windowSeconds) {
        this.taskLimit = taskLimit;
        this.commentLimit = commentLimit;
        this.windowSeconds = windowSeconds;
    }

    public synchronized void checkTaskCreationLimit(String username) {
        checkRateLimit("TASK", username, taskLimit, "task creation");
    }

    public synchronized void checkCommentCreationLimit(String username) {
        checkRateLimit("COMMENT", username, commentLimit, "comment creation");
    }

    private void checkRateLimit(String action, String username, int limit, String actionDescription) {
        if (limit <= 0) {
            return;
        }
        String effectiveUser = (username != null && !username.trim().isEmpty()) ? username.trim().toLowerCase() : "anonymous";
        String key = action + ":" + effectiveUser;

        long now = System.currentTimeMillis();
        long windowStart = now - (windowSeconds * 1000L);

        Deque<Long> timestamps = requestLogs.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<Long>());

        while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
            timestamps.pollFirst();
        }

        if (timestamps.size() >= limit) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded for " + actionDescription + ". Maximum allowed is " + limit + " requests per " + windowSeconds + " seconds."
            );
        }

        timestamps.addLast(now);
    }

    public void setTaskLimit(int taskLimit) {
        this.taskLimit = taskLimit;
    }

    public void setCommentLimit(int commentLimit) {
        this.commentLimit = commentLimit;
    }

    public void setWindowSeconds(int windowSeconds) {
        this.windowSeconds = windowSeconds;
    }

    public int getTaskLimit() {
        return taskLimit;
    }

    public int getCommentLimit() {
        return commentLimit;
    }

    public int getWindowSeconds() {
        return windowSeconds;
    }

    public void reset() {
        requestLogs.clear();
    }
}
