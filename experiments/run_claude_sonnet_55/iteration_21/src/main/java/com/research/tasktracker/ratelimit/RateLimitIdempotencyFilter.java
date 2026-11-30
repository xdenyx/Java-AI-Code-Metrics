package com.research.tasktracker.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/**
 * Applies Idempotency-Key handling to authenticated POST requests under /api and
 * per-user rate limiting to task and comment creation.
 */
@Component
public class RateLimitIdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final int MAX_KEY_LENGTH = 255;

    private static final Pattern[] LIMITED = new Pattern[] {
            Pattern.compile("^/api/projects/\\d+/tasks/?$"),
            Pattern.compile("^/api/tasks/\\d+/subtasks/?$"),
            Pattern.compile("^/api/tasks/\\d+/comments/?$")
    };

    private final RateLimitService rateLimitService;
    private final IdempotencyStore store;
    private final Object[] locks = new Object[64];

    public RateLimitIdempotencyFilter(RateLimitService rateLimitService, IdempotencyStore store) {
        this.rateLimitService = rateLimitService;
        this.store = store;
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!"POST".equalsIgnoreCase(request.getMethod()) || !path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }
        String user = auth.getName();
        boolean limited = isLimited(path);
        String rawKey = request.getHeader(HEADER);

        if (rawKey == null) {
            if (limited && !acquire(user, response)) {
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        String key = rawKey.trim();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            write(response, 400, "Idempotency-Key must be 1-" + MAX_KEY_LENGTH + " characters");
            return;
        }
        byte[] body = request.getInputStream().readAllBytes();
        CachedBodyRequest wrapped = new CachedBodyRequest(request, body);
        String hash = sha256(body);
        String storeKey = user + "|" + path + "|" + key;

        synchronized (locks[(storeKey.hashCode() & 0x7fffffff) % locks.length]) {
            IdempotencyStore.Entry entry = store.find(storeKey, System.currentTimeMillis());
            if (entry != null) {
                if (!entry.getRequestHash().equals(hash)) {
                    write(response, 409, "Idempotency-Key was already used with a different request");
                    return;
                }
                response.setStatus(entry.getStatus());
                response.setHeader("Idempotent-Replay", "true");
                if (entry.getContentType() != null) {
                    response.setContentType(entry.getContentType());
                }
                response.getOutputStream().write(entry.getBody());
                return;
            }
            if (limited && !acquire(user, response)) {
                return;
            }
            ContentCachingResponseWrapper cached = new ContentCachingResponseWrapper(response);
            chain.doFilter(wrapped, cached);
            int status = cached.getStatus();
            if (status >= 200 && status < 300) {
                store.put(storeKey, new IdempotencyStore.Entry(hash, status,
                        cached.getContentAsByteArray(), cached.getContentType(),
                        System.currentTimeMillis()));
            }
            cached.copyBodyToResponse();
        }
    }

    private boolean acquire(String user, HttpServletResponse response) throws IOException {
        long retry = rateLimitService.tryAcquire(user, System.currentTimeMillis());
        if (retry > 0) {
            response.setHeader("Retry-After", String.valueOf(retry));
            write(response, 429, "Rate limit exceeded");
            return false;
        }
        return true;
    }

    private boolean isLimited(String path) {
        for (Pattern p : LIMITED) {
            if (p.matcher(path).matches()) {
                return true;
            }
        }
        return false;
    }

    private void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":" + status + ",\"error\":\"" + message + "\"}");
    }

    static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return new String(data, StandardCharsets.ISO_8859_1);
        }
    }
}
