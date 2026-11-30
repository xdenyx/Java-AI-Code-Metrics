package com.research.tasktracker.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    // Max 10 creations per 1 minute window per user
    private static final int MAX_REQUESTS = 10;
    private static final long WINDOW_SECONDS = 60;

    private final Map<String, RequestWindow> userWindows = new ConcurrentHashMap<>();

    public synchronized void checkRateLimit() {
        String user = getCurrentUserEmail();
        LocalDateTime now = LocalDateTime.now();

        RequestWindow window = userWindows.get(user);
        if (window == null || window.startTime.plusSeconds(WINDOW_SECONDS).isBefore(now)) {
            userWindows.put(user, new RequestWindow(now, 1));
        } else {
            if (window.count >= MAX_REQUESTS) {
                throw new IllegalStateException("Rate limit exceeded: maximum " + MAX_REQUESTS + " creations allowed per minute");
            }
            window.count++;
        }
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }

    private static class RequestWindow {
        LocalDateTime startTime;
        int count;

        RequestWindow(LocalDateTime startTime, int count) {
            this.startTime = startTime;
            this.count = count;
        }
    }
}
