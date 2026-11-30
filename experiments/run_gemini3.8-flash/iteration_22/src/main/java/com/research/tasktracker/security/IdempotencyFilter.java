package com.research.tasktracker.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ErrorResponse;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.service.IdempotencyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;

@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    private final IdempotencyService idempotencyService;
    private final JwtTokenProvider tokenProvider;
    private final ObjectMapper objectMapper;

    public IdempotencyFilter(IdempotencyService idempotencyService,
                             JwtTokenProvider tokenProvider,
                             ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.tokenProvider = tokenProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String idempotencyKey = request.getHeader("Idempotency-Key");
        if (idempotencyKey == null) {
            idempotencyKey = request.getHeader("X-Idempotency-Key");
        }

        if (idempotencyKey == null) {
            filterChain.doFilter(request, response);
            return;
        }

        if (idempotencyKey.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse error = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "Bad Request", "Idempotency-Key header cannot be blank");
            OutputStream out = response.getOutputStream();
            objectMapper.writeValue(out, error);
            out.flush();
            return;
        }

        String cleanKey = idempotencyKey.trim();
        String principal = resolvePrincipal(request);

        Optional<IdempotencyRecord> cached = idempotencyService.getValidRecord(cleanKey, principal);
        if (cached.isPresent()) {
            IdempotencyRecord record = cached.get();
            response.setStatus(record.getResponseStatus());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(record.getResponseBody());
            response.getWriter().flush();
            return;
        }

        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
        try {
            filterChain.doFilter(request, responseWrapper);
            int status = responseWrapper.getStatus();
            if (status >= 200 && status < 300) {
                byte[] content = responseWrapper.getContentAsByteArray();
                String encoding = responseWrapper.getCharacterEncoding() != null ? responseWrapper.getCharacterEncoding() : "UTF-8";
                String body = new String(content, encoding);
                idempotencyService.saveRecord(cleanKey, principal, request.getRequestURI(), status, body);
            }
        } finally {
            responseWrapper.copyBodyToResponse();
        }
    }

    private String resolvePrincipal(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        String bearer = request.getHeader("Authorization");
        if (bearer != null && bearer.startsWith("Bearer ")) {
            String token = bearer.substring(7);
            if (tokenProvider.validateToken(token)) {
                return tokenProvider.getUsernameFromToken(token);
            }
        }
        return "anonymous";
    }
}
