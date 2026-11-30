package com.research.tasktracker.security;

import com.research.tasktracker.model.IdempotencyKey;
import com.research.tasktracker.service.IdempotencyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";
    private static final int MAX_KEY_LENGTH = 200;

    private final ObjectProvider<IdempotencyService> idempotencyServiceProvider;

    public IdempotencyFilter(ObjectProvider<IdempotencyService> idempotencyServiceProvider) {
        this.idempotencyServiceProvider = idempotencyServiceProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        IdempotencyService idempotencyService = idempotencyServiceProvider.getIfAvailable();
        if (idempotencyService == null) {
            chain.doFilter(request, response);
            return;
        }
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String rawKey = request.getHeader(HEADER);
        if (rawKey == null || rawKey.trim().isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        String key = rawKey.trim();
        if (key.length() > MAX_KEY_LENGTH) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"status\":400,\"message\":\"Idempotency-Key must be at most "
                            + MAX_KEY_LENGTH + " characters\"}");
            return;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            chain.doFilter(request, response);
            return;
        }
        String principal = authentication.getName();
        String method = request.getMethod();
        String path = request.getRequestURI();

        Optional<IdempotencyKey> cached = idempotencyService.find(key, principal, method, path);
        if (cached.isPresent()) {
            IdempotencyKey record = cached.get();
            response.setStatus(record.getResponseStatus());
            String ct = record.getContentType();
            if (ct == null || ct.isEmpty()) {
                ct = "application/json";
            }
            response.setContentType(ct);
            response.setHeader(REPLAYED_HEADER, "true");
            String body = record.getResponseBody();
            if (body != null && !body.isEmpty()) {
                response.getWriter().write(body);
            }
            return;
        }

        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        boolean completed = false;
        try {
            chain.doFilter(request, wrapper);
            completed = true;
        } finally {
            int status = wrapper.getStatus();
            if (completed && status >= 200 && status < 300) {
                try {
                    byte[] bodyBytes = wrapper.getContentAsByteArray();
                    String body = new String(bodyBytes, StandardCharsets.UTF_8);
                    String contentType = wrapper.getContentType();
                    idempotencyService.store(key, principal, method, path, status, body, contentType);
                } catch (RuntimeException ignored) {
                    // Never fail the primary request because of an idempotency bookkeeping issue.
                }
            }
            wrapper.copyBodyToResponse();
        }
    }
}
