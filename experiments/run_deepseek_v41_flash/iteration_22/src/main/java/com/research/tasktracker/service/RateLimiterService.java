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

    private final Map<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    private final long windowMs;
    private final int taskLimit;
    private final int commentLimit;

    public RateLimiterService(
            @Value("${app.rate-limit.window-ms:60000}") long windowMs,
            @Value("${app.rate-limit.task-per-window:30}") int taskLimit,
            @Value("${app.rate-limit.comment-per-window:30}") int commentLimit) {
        this.windowMs = windowMs;
        this.taskLimit = taskLimit;
        this.commentLimit = commentLimit;
    }

    public void checkTaskCreation(String user) {
        enforce("task", user, taskLimit);
    }

    public void checkCommentCreation(String user) {
        enforce("comment", user, commentLimit);
    }

    private void enforce(String type, String user, int limit) {
        String effectiveUser = (user == null || user.trim().isEmpty()) ? "anonymous" : user.trim();
        long now = System.currentTimeMillis();
        String bucketKey = type + ":" + effectiveUser;
        Deque<Long> deque = buckets.computeIfAbsent(bucketKey, ignored -> new ConcurrentLinkedDeque<>());
        synchronized (deque) {
            long threshold = now - windowMs;
            while (!deque.isEmpty() && deque.peekFirst() < threshold) {
                deque.pollFirst();
            }
            if (deque.size() >= limit) {
                throw new RateLimitExceededException(
                        "Rate limit exceeded for " + type + " creation (limit " + limit
                                + " per " + (windowMs / 1000) + " seconds)");
            }
            deque.addLast(now);
        }
    }

    public void clear() {
        buckets.clear();
    }

    public void clearUser(String user) {
        if (user == null) {
            return;
        }
        buckets.keySet().removeIf(k -> k.endsWith(":" + user));
    }

    public int getTaskLimit() {
        return taskLimit;
    }

    public int getCommentLimit() {
        return commentLimit;
    }

    public long getWindowMs() {
        return windowMs;
    }
}
