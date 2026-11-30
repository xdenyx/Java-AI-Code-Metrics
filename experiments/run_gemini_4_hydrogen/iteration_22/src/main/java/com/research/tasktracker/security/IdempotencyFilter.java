package com.research.tasktracker.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ErrorResponse;
import com.research.tasktracker.exception.IdempotencyConflictException;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.service.IdempotencyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

@Component
@Order(1)
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    public static final String IDEMPOTENCY_REPLAYED_HEADER = "X-Idempotency-Replayed";
    private static final int MAX_KEY_LENGTH = 255;

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public IdempotencyFilter(IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/") || path.startsWith("/api/auth/")) {
            return true;
        }
        return request.getHeader(IDEMPOTENCY_KEY_HEADER) == null;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String rawKey = request.getHeader(IDEMPOTENCY_KEY_HEADER);
        if (rawKey == null || rawKey.trim().isEmpty()) {
            writeErrorResponse(response, HttpStatus.BAD_REQUEST, "Idempotency-Key header must not be blank");
            return;
        }
        String idempotencyKey = rawKey.trim();
        if (idempotencyKey.length() > MAX_KEY_LENGTH) {
            writeErrorResponse(response, HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header must not exceed " + MAX_KEY_LENGTH + " characters");
            return;
        }

        CachedBodyHttpServletRequest cachedRequest = new CachedBodyHttpServletRequest(request);
        String requestHash = idempotencyService.computeRequestHash(cachedRequest.getCachedBody());
        String principal = resolvePrincipal();
        String requestPath = request.getRequestURI();

        try {
            Optional<IdempotencyRecord> existing = idempotencyService.findValidRecord(
                    principal,
                    HttpMethod.POST.name(),
                    requestPath,
                    idempotencyKey,
                    requestHash
            );
            if (existing.isPresent()) {
                IdempotencyRecord record = existing.get();
                response.setStatus(record.getResponseStatus());
                String contentType = (record.getContentType() != null && !record.getContentType().trim().isEmpty())
                        ? record.getContentType()
                        : MediaType.APPLICATION_JSON_VALUE;
                response.setContentType(contentType);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setHeader(IDEMPOTENCY_REPLAYED_HEADER, "true");
                if (record.getResponseBody() != null) {
                    response.getWriter().write(record.getResponseBody());
                }
                return;
            }
        } catch (IdempotencyConflictException ex) {
            writeErrorResponse(response, HttpStatus.CONFLICT, ex.getMessage());
            return;
        }

        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        filterChain.doFilter(cachedRequest, wrappedResponse);

        int status = wrappedResponse.getStatus();
        if (status >= 200 && status < 300) {
            String responseBody = new String(wrappedResponse.getContentAsByteArray(), StandardCharsets.UTF_8);
            idempotencyService.saveRecord(
                    principal,
                    HttpMethod.POST.name(),
                    requestPath,
                    idempotencyKey,
                    requestHash,
                    status,
                    wrappedResponse.getContentType(),
                    responseBody
            );
        }
        wrappedResponse.copyBodyToResponse();
    }

    private String resolvePrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getName() != null
                && !"anonymousUser".equals(authentication.getName())) {
            return authentication.getName();
        }
        return "ANONYMOUS";
    }

    private void writeErrorResponse(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        ErrorResponse errorResponse = new ErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                LocalDateTime.now(),
                Collections.emptyList()
        );
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), errorResponse);
    }
}